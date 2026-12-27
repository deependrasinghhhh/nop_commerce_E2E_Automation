package com.qa.nopcommerce.listeners;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Page;
import com.qa.nopcommerce.annotation.TestCase;
import com.qa.nopcommerce.config.ConfigReader;
import com.qa.nopcommerce.database.DatabaseManager;
import com.qa.nopcommerce.factory.PlaywrightFactory;
import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.IInvokedMethod;
import org.testng.IInvokedMethodListener;
import org.testng.ISuite;
import org.testng.ISuiteListener;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;
import org.testng.SkipException;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * TestNG Execution Listener capturing failure evidence (screenshots and Playwright zip traces),
 * writing Allure environment/category/executor metadata, classifying failure categories,
 * and closing the database connection pool cleanly at suite completion.
 */
public class TestListener implements ITestListener, ISuiteListener, IInvokedMethodListener {
    private static final Logger log = LoggerFactory.getLogger(TestListener.class);
    private static final String ATTR_EVIDENCE_CAPTURED = "qa.evidence.captured";
    private static final Path ALLURE_RESULTS_DIR = Paths.get(
            System.getProperty("allure.results.directory", "target/allure-results")
    );
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final ThreadLocal<ITestResult> CURRENT_TEST_RESULT = new ThreadLocal<>();
    private final AtomicBoolean suiteMetadataInitialized = new AtomicBoolean(false);

    @Override
    public void onStart(ISuite suite) {
        initializeSuiteMetadataOnce(suite.getName());
    }

    @Override
    public void onFinish(ISuite suite) {
        log.info("Finished TestNG Suite: {}", suite.getName());
        DatabaseManager.closePool();
    }

    @Override
    public void onStart(ITestContext context) {
        log.info("Starting Test Section: {}", context.getName());
        initializeSuiteMetadataOnce(context.getSuite().getName());
    }

    private void initializeSuiteMetadataOnce(String suiteName) {
        if (suiteMetadataInitialized.compareAndSet(false, true)) {
            createEvidenceDirectories();
            writeAllureRunMetadata(suiteName);
            copyAllureCategoriesDefinition();
            writeAllureExecutorMetadata(suiteName);
        }
    }

    @Override
    public void onFinish(ITestContext context) {
        log.info("Finished Test Suite: {}. Passed: {}, Failed: {}, Skipped: {}",
                context.getName(),
                context.getPassedTests().size(),
                context.getFailedTests().size(),
                context.getSkippedTests().size());
    }

    @Override
    public void onTestStart(ITestResult result) {
        String testCaseId = getTestCaseId(result);
        log.info("=== STARTING TEST: {} [TestCaseID: {}] ===", result.getMethod().getMethodName(), testCaseId);
    }

    @Override
    public void beforeInvocation(IInvokedMethod method, ITestResult result) {
        if (!method.isTestMethod()) {
            return;
        }
        CURRENT_TEST_RESULT.set(result);
        if (Allure.getLifecycle().getCurrentRootKey().isPresent()) {
            String testCaseId = getTestCaseId(result);
            String reqId = getRequirementId(result);
            Allure.label("testCaseId", testCaseId);
            if (!reqId.isEmpty()) {
                Allure.label("requirement", reqId);
            }
            Allure.parameter("browser", resolveBrowserName(result));
            Allure.parameter("headless", String.valueOf(ConfigReader.isHeadless()));
            Allure.parameter("environment", ConfigReader.getTestEnvName());
        }
    }

    @Override
    public void afterInvocation(IInvokedMethod method, ITestResult result) {
        if (!method.isTestMethod()) {
            if (result.getStatus() == ITestResult.FAILURE) {
                captureFailureEvidence(result, result.getThrowable());
            }
            return;
        }
        try {
            if (result.getStatus() == ITestResult.FAILURE && result.getThrowable() != null) {
                captureFailureEvidence(result, result.getThrowable());
            }
        } finally {
            CURRENT_TEST_RESULT.remove();
        }
    }

    /**
     * Captures failure evidence immediately (while the failing page is still displayed and
     * Allure's test lifecycle is active) before post-action cleanup navigates elsewhere.
     */
    public static void captureFailureEvidenceIfActive(Throwable failure) {
        if (failure == null || failure instanceof SkipException) {
            return;
        }
        ITestResult activeResult = CURRENT_TEST_RESULT.get();
        if (activeResult != null) {
            captureFailureEvidence(activeResult, failure);
        }
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        String testCaseId = getTestCaseId(result);
        log.info("=== TEST PASSED: {} [TestCaseID: {}] ===", result.getMethod().getMethodName(), testCaseId);
    }

    @Override
    public void onTestFailure(ITestResult result) {
        captureFailureEvidence(result, result.getThrowable());
        String testCaseId = getTestCaseId(result);
        String methodName = result.getMethod().getMethodName();
        String category = classifyFailureCategory(result.getThrowable());
        log.error("=== TEST FAILED: {} [TestCaseID: {}, Category: {}] ===",
                methodName, testCaseId, category, result.getThrowable());
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        String testCaseId = getTestCaseId(result);
        String category = classifyFailureCategory(result.getThrowable());
        if (Allure.getLifecycle().getCurrentRootKey().isPresent()) {
            Allure.label("failureCategory", category);
        }
        log.warn("=== TEST SKIPPED: {} [TestCaseID: {}, Category: {}] ===",
                result.getMethod().getMethodName(), testCaseId, category);
    }

    private static void captureFailureEvidence(ITestResult result, Throwable explicitThrowable) {
        if (Boolean.TRUE.equals(result.getAttribute(ATTR_EVIDENCE_CAPTURED))) {
            return;
        }
        result.setAttribute(ATTR_EVIDENCE_CAPTURED, Boolean.TRUE);

        String methodName = result.getMethod().getMethodName();
        String sanitizedName = methodName + "_" + System.currentTimeMillis();
        Throwable throwable = explicitThrowable != null ? explicitThrowable : result.getThrowable();
        String category = classifyFailureCategory(throwable);
        boolean allureActive = Allure.getLifecycle().getCurrentRootKey().isPresent();
        if (allureActive) {
            Allure.label("failureCategory", category);
        }

        Page page = PlaywrightFactory.getPage();
        if (page != null && ConfigReader.isCaptureScreenshotOnFailure()) {
            try {
                if (!page.isClosed()) {
                    String screenshotPath = "reports/failures/screenshots/" + sanitizedName + ".png";
                    byte[] screenshotBytes = page.screenshot(new Page.ScreenshotOptions()
                            .setPath(Paths.get(screenshotPath))
                            .setFullPage(true));
                    log.info("Saved failure screenshot to {}", screenshotPath);

                    if (allureActive) {
                        Allure.attachment(methodName + " Failure Screenshot",
                                "image/png",
                                new ByteArrayInputStream(screenshotBytes),
                                AttachmentOptions.withFileExtension(".png"));
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to capture screenshot: {}", e.getMessage());
            }
        }

        if (ConfigReader.isRecordTrace()) {
            String tracePath = "reports/failures/traces/" + sanitizedName + "-trace.zip";
            PlaywrightFactory.stopTracing(tracePath);
            try {
                File traceFile = new File(tracePath);
                if (traceFile.exists() && allureActive) {
                    Allure.attachment(methodName + " Execution Trace",
                            "application/zip",
                            new ByteArrayInputStream(Files.readAllBytes(traceFile.toPath())),
                            AttachmentOptions.withFileExtension(".zip"));
                }
            } catch (Exception e) {
                log.warn("Failed to attach trace to Allure: {}", e.getMessage());
            }
        }
    }

    private static String classifyFailureCategory(Throwable t) {
        if (t == null) {
            return "Uncategorized Failure";
        }
        if (t instanceof SkipException) {
            return "Environmental & Infrastructure Blockers";
        }
        if (hasCause(t, java.sql.SQLException.class)
                || hasCauseByClassName(t, "com.zaxxer.hikari.pool.HikariPool$PoolInitializationException")) {
            return "Database Connectivity & SQL Persistence Failures";
        }
        if (hasCause(t, java.net.ConnectException.class)
                || hasCause(t, java.net.UnknownHostException.class)
                || hasCause(t, java.net.SocketTimeoutException.class)) {
            return "Environmental & Infrastructure Blockers";
        }
        if (hasCause(t, IllegalStateException.class) && hasMessageContaining(t, "Missing required secret")) {
            return "Secret & Credential Configuration Errors";
        }
        if (t instanceof AssertionError) {
            return "Product Functional Assertion Defects";
        }
        if (hasCause(t, com.microsoft.playwright.TimeoutError.class)) {
            return "UI Locator Timeout & Synchronization Failures";
        }
        return "Runtime Execution Errors";
    }

    private static String resolveBrowserName(ITestResult result) {
        if (result.getTestContext() != null && result.getTestContext().getCurrentXmlTest() != null) {
            String xmlBrowser = result.getTestContext().getCurrentXmlTest().getParameter("browser");
            if (xmlBrowser != null && !xmlBrowser.trim().isEmpty()) {
                return xmlBrowser.trim();
            }
        }
        return ConfigReader.getBrowser();
    }

    private static boolean hasCause(Throwable root, Class<? extends Throwable> type) {
        Throwable cursor = root;
        for (int depth = 0; cursor != null && depth < 20; depth++) {
            if (type.isInstance(cursor)) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private static boolean hasCauseByClassName(Throwable root, String className) {
        Throwable cursor = root;
        for (int depth = 0; cursor != null && depth < 20; depth++) {
            if (className.equals(cursor.getClass().getName())) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private static boolean hasMessageContaining(Throwable root, String needle) {
        Throwable cursor = root;
        for (int depth = 0; cursor != null && depth < 20; depth++) {
            String msg = cursor.getMessage();
            if (msg != null && msg.contains(needle)) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    private static String resolvePlaywrightVersion() {
        Package pkg = com.microsoft.playwright.Playwright.class.getPackage();
        String version = (pkg != null) ? pkg.getImplementationVersion() : null;
        return (version != null && !version.isBlank()) ? version : "unknown";
    }

    private void writeAllureRunMetadata(String suiteName) {
        try {
            Files.createDirectories(ALLURE_RESULTS_DIR);
            Properties envProps = new Properties();
            envProps.setProperty("Application", "nopCommerce 5.00.1 (.NET 10)");
            envProps.setProperty("Environment", ConfigReader.getTestEnvName());
            envProps.setProperty("Base.URL", ConfigReader.getBaseUrl());
            envProps.setProperty("Admin.URL", ConfigReader.getAdminUrl());
            envProps.setProperty("Browser", ConfigReader.getBrowser());
            envProps.setProperty("Headless", String.valueOf(ConfigReader.isHeadless()));
            envProps.setProperty("Ignore.HTTPS.Errors", String.valueOf(ConfigReader.isIgnoreHttpsErrors()));
            envProps.setProperty("Suite.Name", suiteName);
            envProps.setProperty("Axe.Threshold", ConfigReader.getA11yFailOnImpact());
            envProps.setProperty("Threads.Override", System.getProperty("threadCount", "suite default"));
            envProps.setProperty("Git.Commit", System.getenv().getOrDefault("GITHUB_SHA",
                    System.getenv().getOrDefault("GIT_COMMIT", "local working tree")));
            envProps.setProperty("OS", System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ")");
            envProps.setProperty("Java.Version", System.getProperty("java.version"));
            envProps.setProperty("Playwright.Version", resolvePlaywrightVersion());
            envProps.setProperty("Run.Timestamp.UTC", Instant.now().toString());

            Path envFile = ALLURE_RESULTS_DIR.resolve("environment.properties");
            try (FileOutputStream fos = new FileOutputStream(envFile.toFile())) {
                envProps.store(fos, "Allure Execution Run Metadata");
            }
        } catch (Exception e) {
            log.warn("Could not write Allure environment.properties: {}", e.getMessage());
        }
    }

    private void copyAllureCategoriesDefinition() {
        try {
            Files.createDirectories(ALLURE_RESULTS_DIR);
            Path targetCategories = ALLURE_RESULTS_DIR.resolve("categories.json");
            Path srcCategories = Paths.get("src/test/resources/categories.json");
            if (Files.exists(srcCategories)) {
                Files.copy(srcCategories, targetCategories, StandardCopyOption.REPLACE_EXISTING);
            } else {
                try (InputStream is = getClass().getClassLoader().getResourceAsStream("categories.json")) {
                    if (is != null) {
                        Files.copy(is, targetCategories, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not copy Allure categories.json: {}", e.getMessage());
        }
    }

    private void writeAllureExecutorMetadata(String suiteName) {
        try {
            Files.createDirectories(ALLURE_RESULTS_DIR);
            String ciType = System.getenv("GITHUB_ACTIONS") != null ? "GitHub Actions"
                    : (System.getenv("JENKINS_URL") != null ? "Jenkins CI" : "Local Maven Runner");
            String buildName = System.getenv("GITHUB_RUN_ID") != null
                    ? "GH-Run-" + System.getenv("GITHUB_RUN_ID")
                    : (System.getenv("BUILD_TAG") != null ? System.getenv("BUILD_TAG") : suiteName);
            String rawBuildOrder = System.getenv("GITHUB_RUN_NUMBER") != null
                    ? System.getenv("GITHUB_RUN_NUMBER")
                    : System.getenv("BUILD_NUMBER");
            int buildOrder = 1;
            if (rawBuildOrder != null && !rawBuildOrder.isBlank()) {
                try {
                    buildOrder = Integer.parseInt(rawBuildOrder.trim());
                } catch (NumberFormatException ignored) {
                    buildOrder = 1;
                }
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("name", ciType);
            payload.put("type", ciType.toLowerCase().replace(" ", "_"));
            payload.put("buildName", buildName);
            payload.put("buildOrder", buildOrder);
            payload.put("reportName", "nopCommerce 5.00.1 E2E Allure Report");

            String executorJson = OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(payload) + "\n";
            Files.writeString(ALLURE_RESULTS_DIR.resolve("executor.json"), executorJson, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("Could not write Allure executor.json: {}", e.getMessage());
        }
    }

    private String getTestCaseId(ITestResult result) {
        TestCase tc = result.getMethod().getConstructorOrMethod().getMethod().getAnnotation(TestCase.class);
        if (tc != null) {
            return tc.value();
        }
        TestCase classTc = result.getTestClass().getRealClass().getAnnotation(TestCase.class);
        if (classTc != null) {
            return classTc.value();
        }
        return "UNANNOTATED";
    }

    private String getRequirementId(ITestResult result) {
        TestCase tc = result.getMethod().getConstructorOrMethod().getMethod().getAnnotation(TestCase.class);
        return (tc != null && tc.requirementId() != null) ? tc.requirementId() : "";
    }

    private void createEvidenceDirectories() {
        try {
            Files.createDirectories(Paths.get("reports/failures/screenshots"));
            Files.createDirectories(Paths.get("reports/failures/traces"));
        } catch (Exception e) {
            log.warn("Could not pre-create evidence directories: {}", e.getMessage());
        }
    }
}
