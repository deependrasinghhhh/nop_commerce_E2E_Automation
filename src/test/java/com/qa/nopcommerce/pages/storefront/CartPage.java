package com.qa.nopcommerce.pages.storefront;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.assertions.PlaywrightAssertions;

import java.math.BigDecimal;
import java.util.List;

/**
 * Page Object representing nopCommerce Shopping Cart page (/cart).
 */
public class CartPage extends BasePage {

    private final Locator cartRows;
    private final Locator updateCartButton;
    private final Locator discountCodeInput;
    private final Locator applyDiscountButton;
    private final Locator couponMessage;
    private final Locator removeDiscountButton;
    private final Locator discountRowSummary;
    private final Locator subTotalSummary;
    private final Locator termsOfServiceCheckbox;
    private final Locator termsWarningDialog;
    private final Locator termsWarningCloseButton;
    private final Locator checkoutButton;
    private final Locator orderTotal;
    private final Locator emptyCartMessage;

    public CartPage(Page page) {
        super(page);
        this.cartRows = page.locator("table.cart tbody tr");
        this.updateCartButton = page.locator("#updatecart");
        this.discountCodeInput = page.locator("#discountcouponcode");
        this.applyDiscountButton = page.locator("#applydiscountcouponcode");
        this.couponMessage = page.locator(".coupon-box .message-success, .coupon-box .message-failure, .coupon-box .message, .message-error");
        this.removeDiscountButton = page.locator("button.remove-discount-button, button[name*='removediscount']");
        this.discountRowSummary = page.locator(".order-total-discount .value-summary, .cart-total .discount-total");
        this.subTotalSummary = page.locator(".order-subtotal .value-summary");
        this.termsOfServiceCheckbox = page.locator("#termsofservice");
        this.termsWarningDialog = page.locator("#terms-of-service-warning-box");
        this.termsWarningCloseButton = page.locator(".ui-dialog:has(#terms-of-service-warning-box) button.ui-dialog-titlebar-close");
        this.checkoutButton = page.locator("#checkout");
        this.orderTotal = page.locator(".order-total .value-summary");
        this.emptyCartMessage = page.locator(".no-data");
    }

    public int getCartItemCount() {
        return getCount(cartRows);
    }

    public boolean hasCartItemCount(int expectedCount) {
        return waitForCount(cartRows, expectedCount);
    }

    public boolean isCheckoutButtonVisible() {
        return waitForVisible(checkoutButton);
    }

    public String getItemQuantity(int rowIndex) {
        return cartRows.nth(rowIndex).locator("input.qty-input").inputValue();
    }

    public boolean hasItemQuantity(int rowIndex, String expectedQuantity) {
        return waitForCondition(() -> cartRows.count() > rowIndex
                && expectedQuantity.equals(cartRows.nth(rowIndex)
                        .locator("input.qty-input")
                        .inputValue(new Locator.InputValueOptions().setTimeout(1000))));
    }

    public List<String> getCartProductNames() {
        return page.locator("table.cart .product-name").allInnerTexts();
    }

    public boolean containsProduct(String productName) {
        return waitForCondition(() -> getCartProductNames().stream().anyMatch(name -> name.contains(productName)));
    }

    public void updateQuantity(int rowIndex, int newQty) {
        Locator qtyInput = cartRows.nth(rowIndex).locator("input.qty-input");
        fill(qtyInput, String.valueOf(newQty));
        if (updateCartButton.count() > 0 && waitForVisible(updateCartButton, 3_000)) {
            click(updateCartButton);
        } else {
            // The auto-update form submits on change. Enter can also submit the form.
            qtyInput.blur();
        }
        // fill changes the live value, but only the refreshed cart renders the new default.
        PlaywrightAssertions.assertThat(qtyInput).hasAttribute("value", String.valueOf(newQty));
    }

    public void removeItem(int rowIndex) {
        int before = getCount(cartRows);
        Locator removeBtn = cartRows.nth(rowIndex).locator("button.remove-btn");
        click(removeBtn);
        if (before > 0) {
            requireReady(waitForCountLessThan(cartRows, before), "cartRows");
        }
        waitForLoad();
    }

    public void clearCart() {
        waitForLoad();
        while (true) {
            int before = cartRows.count();
            if (before == 0) {
                return;
            }
            Locator removeBtn = cartRows.first().locator("button.remove-btn");
            if (!removeBtn.isVisible()) {
                throw new IllegalStateException(String.format(
                        "Unable to clear cart: remove button is not visible for the first of %d cart row(s)", before));
            }
            click(removeBtn);
            if (!waitForCountLessThan(cartRows, before)) {
                throw new IllegalStateException(String.format(
                        "Unable to clear cart: removing the first item did not reduce cart row count from %d", before));
            }
            waitForLoad();
            int after = cartRows.count();
            if (after >= before) {
                throw new IllegalStateException(String.format(
                        "Unable to clear cart: cart row count did not decrease after removal (before=%d, after=%d)",
                        before, after));
            }
        }
    }

    public void applyCouponCode(String couponCode) {
        fill(discountCodeInput, couponCode);
        click(applyDiscountButton);
    }

    public void removeAppliedCouponIfPresent() {
        if (waitForVisible(removeDiscountButton, 2_000)) {
            click(removeDiscountButton);
            waitForLoad();
            requireReady(waitForCondition(() -> !isVisible(removeDiscountButton), 5_000), "discount to be removed");
        }
    }

    public String getCouponMessageText() {
        requireReady(waitForVisible(couponMessage), "couponMessage");
        return getOptionalText(couponMessage);
    }

    public void assertCouponRejected() {
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(
                page.locator(".coupon-box .message-failure, .coupon-box .message:not(.message-success)").first())
                .containsText("The coupon code cannot be found");
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(discountRowSummary).hasCount(0);
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(removeDiscountButton).hasCount(0);
    }

    public boolean isCouponMessageDisplayed() {
        return waitForVisible(couponMessage);
    }

    public boolean isDiscountApplied() {
        return waitForVisible(discountRowSummary);
    }

    public String getEmptyCartText() {
        return getText(emptyCartMessage);
    }

    private void waitForCartHandlersReady() {
        waitForLoad();
        page.waitForFunction(
                "() => document.readyState === 'complete' " +
                        "&& typeof window.jQuery !== 'undefined' " +
                        "&& window.jQuery.isReady === true " +
                        "&& typeof window.jQuery.fn.dialog === 'function'",
                null,
                new Page.WaitForFunctionOptions().setTimeout(15_000));
    }

    public void acceptTermsOfService() {
        if (!waitForVisible(checkoutButton)) {
            throw new IllegalStateException("Checkout button did not become visible on the cart page");
        }
        waitForCartHandlersReady();
        int checkboxCount = termsOfServiceCheckbox.count();
        if (checkboxCount == 0) {
            return;
        }
        try {
            termsOfServiceCheckbox.first().check();
        } catch (com.microsoft.playwright.PlaywrightException e) {
            throw new IllegalStateException("Unable to accept the Terms of Service checkbox on the cart page", e);
        }
    }

    public void clickCheckoutWithoutTerms() {
        if (!waitForVisible(checkoutButton)) {
            throw new IllegalStateException("Checkout button did not become visible on the cart page");
        }
        waitForCartHandlersReady();
        if (termsOfServiceCheckbox.count() > 0 && termsOfServiceCheckbox.first().isChecked()) {
            termsOfServiceCheckbox.first().uncheck();
        }
        click(checkoutButton);
    }

    public boolean isTermsWarningVisible() {
        return waitForVisible(termsWarningDialog, 5_000);
    }

    public void closeTermsWarningDialog() {
        if (waitForVisible(termsWarningCloseButton, 2_000)) {
            click(termsWarningCloseButton);
            requireReady(waitForCondition(() -> !isVisible(termsWarningDialog), 5_000), "terms dialog to close");
        } else if (isVisible(termsWarningDialog)) {
            page.keyboard().press("Escape");
            requireReady(waitForCondition(() -> !isVisible(termsWarningDialog), 5_000), "terms dialog to close");
        }
    }

    public CheckoutPage proceedToCheckout() {
        acceptTermsOfService();
        click(checkoutButton);
        return new CheckoutPage(page);
    }

    public String getSubTotal() {
        return getText(subTotalSummary);
    }

    public BigDecimal getSubTotalAmount() {
        String normalized = getSubTotal().replaceAll("[^0-9,.-]", "").replace(",", "");
        if (normalized.isBlank()) {
            throw new IllegalStateException("Cart subtotal was empty or not numeric");
        }
        return new BigDecimal(normalized);
    }

    public String getOrderTotal() {
        return getText(orderTotal);
    }

    public BigDecimal getOrderTotalAmount() {
        String normalized = getOrderTotal().replaceAll("[^0-9,.-]", "").replace(",", "");
        if (normalized.isBlank()) {
            throw new IllegalStateException("Cart order total was empty or not numeric");
        }
        return new BigDecimal(normalized);
    }

    public boolean isCartEmpty() {
        return waitForVisible(emptyCartMessage) && getText(emptyCartMessage).contains("empty");
    }
}
