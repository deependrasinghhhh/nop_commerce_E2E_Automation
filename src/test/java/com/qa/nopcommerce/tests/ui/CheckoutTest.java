package com.qa.nopcommerce.tests.ui;

import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.qa.nopcommerce.annotation.TestCase;
import com.qa.nopcommerce.base.StoreTest;
import com.qa.nopcommerce.pages.storefront.CartPage;
import com.qa.nopcommerce.pages.storefront.CheckoutPage;
import com.qa.nopcommerce.pages.storefront.OrderSuccessPage;
import com.qa.nopcommerce.pages.storefront.ProductDetailsPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.regex.Pattern;

@Epic("Storefront Core")
@Feature("Order Placement & Checkout Flow")
public class CheckoutTest extends StoreTest {

    private static final String SIMPLE_PRODUCT_SLUG = "/apple-macbook-pro";

    @Test(groups = {"ui", "checkout", "smoke"})
    @TestCase(value = "TC-CHK-001", requirementId = "REQ-CHK-001")
    @Severity(SeverityLevel.BLOCKER)
    @Description("Verify checkout initialization from cart enforces Terms of Service before redirecting to checkout/login")
    public void testCheckoutInitiation() {
        runWithCleanup("checkout Terms of Service enforcement", () -> {
            navigateTo(SIMPLE_PRODUCT_SLUG);
            ProductDetailsPage productPage = new ProductDetailsPage(getPage());
            productPage.clickAddToCart();
            Assert.assertTrue(productPage.isNotificationBannerVisible(), "Expected notification banner");

            navigateTo("/cart");
            CartPage cartPage = new CartPage(getPage());
            cartPage.clickCheckoutWithoutTerms();
            Assert.assertTrue(cartPage.isTermsWarningVisible(),
                    "Expected Terms of Service warning dialog when clicking Checkout unchecked");
            PlaywrightAssertions.assertThat(getPage()).hasURL(Pattern.compile(".*/cart.*"));
            cartPage.closeTermsWarningDialog();

            cartPage.proceedToCheckout();
            PlaywrightAssertions.assertThat(getPage()).hasURL(Pattern.compile(".*(checkout|login).*"));
        }, () -> {
            navigateTo("/cart");
            new CartPage(getPage()).clearCart();
        });
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-002", requirementId = "REQ-CHK-002")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify guest checkout option opens the billing address form")
    public void testCheckoutBillingAddressForm() {
        runWithCleanup("guest checkout billing form", () -> {
            navigateTo(SIMPLE_PRODUCT_SLUG);
            ProductDetailsPage productPage = new ProductDetailsPage(getPage());
            productPage.clickAddToCart();
            Assert.assertTrue(productPage.isNotificationBannerVisible(), "Expected notification banner");

            navigateTo("/cart");
            CartPage cartPage = new CartPage(getPage());
            CheckoutPage checkoutPage = cartPage.proceedToCheckout();

            checkoutPage.clickCheckoutAsGuest();

            Assert.assertTrue(checkoutPage.isBillingStepVisible(),
                    "Expected billing address form or container to be visible");
        }, () -> {
            navigateTo("/cart");
            new CartPage(getPage()).clearCart();
        });
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-003", requirementId = "REQ-CHK-003")
    @Severity(SeverityLevel.CRITICAL)
    public void testBillingAdvancesToShipping() {
        withGuest(email -> enterBilling(email, true));
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-006", requirementId = "REQ-CHK-004")
    @Severity(SeverityLevel.CRITICAL)
    public void testGroundShipping() {
        withGuest(email -> {
            CheckoutPage checkout = enterBilling(email, true);
            PlaywrightAssertions.assertThat(getPage().locator("label").filter(
                    new com.microsoft.playwright.Locator.FilterOptions().setHasText("Ground")).first()).containsText("$0.00");
            checkout.selectShippingMethodAndContinue();
            Assert.assertTrue(checkout.isPaymentMethodOptionVisible());
        });
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-008", requirementId = "REQ-CHK-005")
    @Severity(SeverityLevel.CRITICAL)
    public void testCheckoutPaymentMethodOptions() {
        withGuest(email -> {
            CheckoutPage checkout = enterBilling(email, true);
            checkout.continueToPaymentMethod();
            Assert.assertTrue(checkout.isPaymentMethodOptionVisible());
            Assert.assertTrue(checkout.getPaymentMethodOptionCount() >= 1);
        });
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-010", requirementId = "REQ-CHK-006")
    @Severity(SeverityLevel.CRITICAL)
    public void testGuestOrderConfirmationAndCompletion() {
        withGuest(email -> {
            placeOrder(email, true);
            new OrderSuccessPage(getPage()).clickContinue();
            navigateTo("/cart");
            Assert.assertTrue(new CartPage(getPage()).isCartEmpty());
            PlaywrightAssertions.assertThat(getPage().locator("#topcartlink .cart-qty")).hasText("(0)");
        });
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-011", requirementId = "REQ-CHK-007")
    @Severity(SeverityLevel.CRITICAL)
    public void testRegisteredCheckoutUsesSavedAddress() {
        withCustomer(customer -> {
            navigateTo("/customer/addresses");
            var info = new com.qa.nopcommerce.pages.storefront.CustomerInfoPage(getPage());
            info.addNewAddress("Alex", "CustomerQA", customer.email(), "United States of America",
                    "Texas", "Austin", "301 Saved Address", "78701", "5125550199");
            Assert.assertTrue(info.isAddressCardVisible("301 Saved Address"));
            beginCheckout(false);
            PlaywrightAssertions.assertThat(getPage().locator("#billing-address-select option:checked"))
                    .containsText("301 Saved Address");
        });
    }

    @Test(groups = {"ui", "checkout"})
    @TestCase(value = "TC-CHK-012", requirementId = "REQ-CHK-006")
    @Severity(SeverityLevel.CRITICAL)
    public void testCompletedOrderDetails() {
        withGuest(email -> {
            int id = placeOrder(email, true);
            getPage().locator("a[href*='orderdetails/']").first().click();
            verifyDetails(id);
        });
    }
}
