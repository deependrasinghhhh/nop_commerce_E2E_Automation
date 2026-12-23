package com.qa.nopcommerce.tests.api;

import com.microsoft.playwright.APIRequest;
import com.microsoft.playwright.APIRequestContext;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Playwright;
import com.qa.nopcommerce.annotation.TestCase;
import com.qa.nopcommerce.config.ConfigReader;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Epic("Integration & HTTP Surface")
@Feature("Storefront & Admin HTTP Endpoint Probing")
public class ApiEndpointTest {

    private Playwright playwright;
    private APIRequestContext requestContext;
    private String baseUrl;

    @org.testng.annotations.BeforeClass(alwaysRun = true)
    public void startDriver() {
        playwright = Playwright.create();
    }

    @BeforeMethod(alwaysRun = true)
    public void setupApiContext() {
        baseUrl = ConfigReader.getBaseUrl();
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", "NopCommerce-API-Probe/1.0");
        requestContext = playwright.request().newContext(new APIRequest.NewContextOptions()
                .setBaseURL(baseUrl)
                .setIgnoreHTTPSErrors(ConfigReader.isIgnoreHttpsErrors())
                .setExtraHTTPHeaders(headers));
    }

    @AfterMethod(alwaysRun = true)
    public void tearDownApiContext() {
        if (requestContext != null) {
            requestContext.dispose();
        }
    }

    @org.testng.annotations.AfterClass(alwaysRun = true)
    public void stopDriver() {
        if (playwright != null) {
            playwright.close();
        }
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-001", requirementId = "REQ-API-001")
    @Severity(SeverityLevel.BLOCKER)
    @Description("Verify storefront root HTTP endpoint returns 200 OK and nopCommerce HTML payload")
    public void testStorefrontRootEndpoint() {
        APIResponse response = requestContext.get("/");
        int status = response.status();
        Assert.assertEquals(status, 200, "Expected HTTP 200 OK from isolated storefront root, received: " + status);
        Assert.assertTrue(response.text().contains("nopCommerce"), "Root HTML body must contain nopCommerce branding");
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-002", requirementId = "REQ-API-001")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify registration HTTP route returns 200 OK and valid registration form HTML")
    public void testCustomerRegisterEndpoint() {
        APIResponse response = requestContext.get("/register");
        int status = response.status();
        Assert.assertEquals(status, 200, "Expected HTTP 200 OK on /register, received: " + status);
        Assert.assertTrue(response.text().contains("Register"), "Expected registration page content");
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-003", requirementId = "REQ-API-001")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify customer login HTTP route returns 200 OK and text/html content type")
    public void testCustomerLoginEndpoint() {
        APIResponse response = requestContext.get("/login");
        int status = response.status();
        Assert.assertEquals(status, 200, "Expected HTTP 200 OK on /login, received: " + status);

        String contentType = response.headers().get("content-type");
        Assert.assertNotNull(contentType);
        Assert.assertTrue(contentType.contains("text/html"), "Expected text/html content type");
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-005", requirementId = "REQ-API-001")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify non-existent route returns 404 Not Found or redirect to page-not-found")
    public void testNonExistentRouteHandling() {
        APIResponse response = requestContext.get("/non-existent-page-qa-probe-404",
                com.microsoft.playwright.options.RequestOptions.create().setMaxRedirects(0));
        int status = response.status();
        Assert.assertTrue(status == 404 || status == 302,
                "Expected 404 Not Found or 302 redirect on unknown route, received: " + status);
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-007", requirementId = "REQ-API-002")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify protected administration portal root responds with HTTP 302 redirect to /login")
    public void testAdminPortalEndpoint() {
        String adminUrl = ConfigReader.getAdminUrl();
        APIResponse response = requestContext.get(adminUrl,
                com.microsoft.playwright.options.RequestOptions.create().setMaxRedirects(0));
        int status = response.status();
        Assert.assertEquals(status, 302,
                "Expected HTTP 302 Found redirect for unauthenticated admin request (" + adminUrl + "), received: " + status);
        String location = response.headers().get("location");
        Assert.assertNotNull(location, "Expected Location redirect header on " + adminUrl);
        Assert.assertTrue(location.toLowerCase(Locale.ROOT).contains("login"),
                "Expected admin redirect Location header to point to login, received: " + location);
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-009", requirementId = "REQ-API-004")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify state-modifying POST request without anti-forgery token is rejected with HTTP 400")
    public void testPostWithoutAntiForgeryTokenRejection() {
        com.microsoft.playwright.options.FormData formData = com.microsoft.playwright.options.FormData.create()
                .set("Email", "unauthorized@example.com")
                .set("Password", "InvalidProbePass");

        APIResponse response = requestContext.post("/login", com.microsoft.playwright.options.RequestOptions.create()
                .setForm(formData));

        int status = response.status();
        Assert.assertEquals(status, 400,
                "Expected HTTP 400 anti-forgery rejection, received: " + status);
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-004", requirementId = "REQ-API-001")
    @Severity(SeverityLevel.CRITICAL)
    public void testCartRoute() {
        APIResponse response = requestContext.get("/cart",
                com.microsoft.playwright.options.RequestOptions.create().setMaxRedirects(0));
        Assert.assertEquals(response.status(), 200);
        Assert.assertTrue(response.text().contains("shopping-cart-page"));
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-006", requirementId = "REQ-API-002")
    public void testCustomerInfoRedirect() {
        APIResponse response = requestContext.get("/customer/info",
                com.microsoft.playwright.options.RequestOptions.create().setMaxRedirects(0));
        Assert.assertEquals(response.status(), 302);
        Assert.assertEquals(java.net.URI.create(response.headers().get("location")).getPath(), "/login");
    }

    @Test(groups = {"api"})
    @TestCase(value = "TC-API-008", requirementId = "REQ-API-003")
    public void testFormTokenIssuance() {
        for (String route : java.util.List.of("/register", "/login")) {
            APIResponse response = requestContext.get(route);
            Assert.assertEquals(response.status(), 200);
            Assert.assertTrue(java.util.regex.Pattern.compile(
                    "<input(?=[^>]*name=\"__RequestVerificationToken\")(?=[^>]*type=\"hidden\")(?=[^>]*value=\"[^\"]+\")[^>]*>")
                    .matcher(response.text()).find(), "Missing form token on " + route);
            Assert.assertTrue(requestContext.storageState().contains(".Nop.Antiforgery"), "Missing form cookie");
        }
    }
}
