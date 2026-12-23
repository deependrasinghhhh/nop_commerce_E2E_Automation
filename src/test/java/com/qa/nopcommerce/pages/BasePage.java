package com.qa.nopcommerce.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Response;
import com.microsoft.playwright.options.SelectOption;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.qa.nopcommerce.config.ConfigReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BooleanSupplier;

/**
 * Base Page providing common locator wrappers and navigation hooks.
 *
 * <p>Playwright's {@link Locator} operations ({@code fill}, {@code click}, {@code innerText})
 * already perform auto-waiting (visible, enabled, editable) before acting.</p>
 */
public abstract class BasePage {
    protected final Page page;
    protected final Logger log = LoggerFactory.getLogger(getClass());

    protected BasePage(Page page) {
        this.page = page;
    }

    public Page getPage() {
        return this.page;
    }

    public String getTitle() {
        return page.title();
    }

    public String getUrl() {
        return page.url();
    }

    public void waitForLoad() {
        page.waitForLoadState();
    }

    protected void fill(Locator locator, String value) {
        locator.fill(value);
    }

    protected void click(Locator locator) {
        locator.click();
    }

    protected static double getDefaultWaitTimeoutMs() {
        return Math.max(15_000, ConfigReader.getDefaultTimeout());
    }

    protected String getText(Locator locator) {
        return locator.first().innerText().trim();
    }

    protected String getOptionalText(Locator locator) {
        int count = locator.count();
        for (int i = 0; i < count; i++) {
            Locator candidate = locator.nth(i);
            if (candidate.isVisible()) {
                return candidate.innerText().trim();
            }
        }
        return "";
    }

    protected boolean isVisible(Locator locator) {
        return locator.first().isVisible();
    }

    protected boolean waitForVisible(Locator locator) {
        return waitForVisible(locator, getDefaultWaitTimeoutMs());
    }

    protected boolean waitForVisible(Locator locator, double timeoutMs) {
        return waitForAnyVisible(timeoutMs, locator);
    }

    protected boolean waitForAnyVisible(Locator... locators) {
        return waitForAnyVisible(getDefaultWaitTimeoutMs(), locators);
    }

    protected boolean waitForAnyVisible(double timeoutMs, Locator... locators) {
        return waitForCondition(() -> {
            for (Locator locator : locators) {
                int count = locator.count();
                for (int i = 0; i < count; i++) {
                    if (locator.nth(i).isVisible()) {
                        return true;
                    }
                }
            }
            return false;
        }, timeoutMs);
    }

    protected void requireReady(boolean condition, String description) {
        if (!condition) throw new IllegalStateException("Timed out waiting for " + description + " on " + page.url());
    }

    protected boolean waitForCondition(BooleanSupplier condition) {
        return waitForCondition(condition, getDefaultWaitTimeoutMs());
    }

    protected boolean waitForCondition(BooleanSupplier condition, double timeoutMs) {
        long timeoutNanos = (long) (Math.max(0.0, timeoutMs) * 1_000_000L);
        long deadlineNanos = System.nanoTime() + timeoutNanos;
        while (true) {
            try {
                if (page.isClosed()) {
                    throw new IllegalStateException("Cannot wait for a page condition because the Playwright page is closed");
                }
                if (condition.getAsBoolean()) {
                    return true;
                }
            } catch (PlaywrightException e) {
                String msg = e.getMessage();
                if (msg == null || (!msg.contains("Execution context was destroyed")
                        && !msg.contains("Cannot find context")
                        && !msg.contains("not attached"))) {
                    log.warn("Non-transient PlaywrightException encountered during condition wait: {}", e.getMessage(), e);
                    throw e;
                }
            }
            long remainingMs = (deadlineNanos - System.nanoTime()) / 1_000_000L;
            if (remainingMs <= 0) {
                return false;
            }
            java.util.concurrent.locks.LockSupport.parkNanos(
                    java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(Math.min(100L, remainingMs)));
            if (Thread.currentThread().isInterrupted()) {
                return false;
            }
        }
    }

    protected boolean waitForTextContains(Locator locator, String expectedSubstring) {
        return waitForCondition(() -> {
            int count = locator.count();
            for (int i = 0; i < count; i++) {
                Locator nth = locator.nth(i);
                try {
                    if (nth.isVisible() && nth.innerText(new Locator.InnerTextOptions().setTimeout(1_000))
                            .trim().contains(expectedSubstring)) {
                        return true;
                    }
                } catch (com.microsoft.playwright.TimeoutError ignored) {
                    // Element detached or re-rendered between visibility check and innerText; retry in poll loop.
                }
            }
            return false;
        });
    }

    protected boolean waitForCount(Locator locator, int expectedCount) {
        return waitForCondition(() -> locator.count() == expectedCount);
    }

    protected boolean waitForMinCount(Locator locator, int minCount) {
        return waitForCondition(() -> locator.count() >= minCount);
    }

    protected boolean waitForCountLessThan(Locator locator, int maxExclusive) {
        return waitForCondition(() -> locator.count() < maxExclusive);
    }

    protected int getCount(Locator locator) {
        return locator.count();
    }

    protected void selectCountryIfChanged(Locator countryDropdown, String countryLabel, boolean waitForStatesXhr) {
        Locator checkedOption = countryDropdown.locator("option:checked");
        String currentCountry = checkedOption.count() > 0 ? checkedOption.first().innerText().trim() : "";
        if (countryLabel.equalsIgnoreCase(currentCountry)) {
            return;
        }

        if (waitForStatesXhr) {
            Response statesResponse = page.waitForResponse(
                    response -> response.url().contains("/country/getstatesbycountryid") && response.ok(),
                    () -> countryDropdown.selectOption(new SelectOption().setLabel(countryLabel)));
            String responseFailure = statesResponse.finished();
            if (responseFailure != null) {
                throw new IllegalStateException(
                        "Could not load state/province options for " + countryLabel + ": " + responseFailure);
            }
        } else {
            countryDropdown.selectOption(new SelectOption().setLabel(countryLabel));
        }

        Locator loadingProgress = page.locator("#states-loading-progress");
        if (loadingProgress.count() > 0) {
            loadingProgress.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.HIDDEN)
                    .setTimeout(15_000));
        }
    }

    protected void selectExactStateOption(Locator stateDropdown, String stateSelectCssSelector, String stateLabel) {
        if (stateLabel == null || stateLabel.isBlank()) {
            throw new IllegalArgumentException("A state/province label is required for this address.");
        }

        page.waitForFunction(
                "args => { const select = document.querySelector(args.selector); " +
                        "return select && Array.from(select.options).some(option => option.textContent.trim() === args.state); }",
                java.util.Map.of("selector", stateSelectCssSelector, "state", stateLabel),
                new Page.WaitForFunctionOptions().setTimeout(15_000));

        stateDropdown.selectOption(new SelectOption().setLabel(stateLabel));

        page.waitForFunction(
                "args => { const select = document.querySelector(args.selector); " +
                        "return select && select.selectedOptions.length === 1 && " +
                        "select.selectedOptions[0].textContent.trim() === args.state && " +
                        "select.value !== '' && select.value !== '0'; }",
                java.util.Map.of("selector", stateSelectCssSelector, "state", stateLabel),
                new Page.WaitForFunctionOptions().setTimeout(15_000));
    }
}
