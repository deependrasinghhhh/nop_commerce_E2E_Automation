package com.qa.nopcommerce.base;

import com.microsoft.playwright.Page;
import com.qa.nopcommerce.database.DatabaseManager;
import com.qa.nopcommerce.pages.*;
import io.qameta.allure.Allure;
import org.testng.Assert;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.function.Consumer;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

/** Shared customer and order fixtures. Each callback owns one fresh identity. */
public abstract class StoreTest extends BaseTest {
    protected record Customer(String email, String password) {}

    protected void withCustomer(Consumer<Customer> body) {
        Customer customer = new Customer(DatabaseManager.newCustomerEmail(false), "QaTest@" + UUID.randomUUID());
        runWithCleanup("registered account", () -> {
            Allure.step("Register a unique storefront customer", () -> {
                navigateTo("/register");
                RegisterPage form = new RegisterPage(getPage());
                form.selectGender("male");
                form.fillRegistrationForm("Alex", "CustomerQA", customer.email(), "QA",
                        customer.password(), customer.password());
                form.clickRegisterButton();
                Assert.assertTrue(form.isRegistrationSuccess());
                Assert.assertTrue(new HomePage(getPage()).isCustomerLoggedIn());
            });
            body.accept(customer);
        }, () -> Assert.assertEquals(DatabaseManager.deleteIsolatedCustomerByEmail(customer.email()), 1));
    }

    protected CheckoutPage beginCheckout(boolean guest) {
        return Allure.step("Add two MacBooks and start checkout", () -> {
            navigateTo("/apple-macbook-pro");
            ProductDetailsPage product = new ProductDetailsPage(getPage());
            product.setQuantity(2);
            product.clickAddToCart();
            Assert.assertTrue(product.getNotificationText().contains("added to your shopping cart"));
            navigateTo("/cart");
            CartPage cart = new CartPage(getPage());
            Assert.assertTrue(cart.hasItemQuantity(0, "2"));
            Assert.assertEquals(cart.getSubTotalAmount().compareTo(new BigDecimal("3600")), 0);
            CheckoutPage checkout = cart.proceedToCheckout();
            if (guest) checkout.clickCheckoutAsGuest();
            return checkout;
        });
    }

    protected CheckoutPage enterBilling(String email, boolean guest) {
        CheckoutPage checkout = beginCheckout(guest);
        Allure.step("Save the Austin billing address", () -> {
            Assert.assertTrue(checkout.isBillingStepVisible());
            checkout.fillBillingAddress("QA", "OrderE2E", email, "United States of America", "Texas",
                    "Austin", "202 E2E Checkout Blvd", "78701", "5125550188");
            checkout.expectGroundShipping();
        });
        return checkout;
    }

    protected void withGuest(Consumer<String> body) {
        String email = DatabaseManager.newCustomerEmail(true);
        runWithCleanup("guest checkout", () -> body.accept(email),
                () -> Assert.assertEquals(DatabaseManager.deleteIsolatedCustomerByEmail(email), 1));
    }

    protected int placeOrder(String email, boolean guest) {
        CheckoutPage checkout = enterBilling(email, guest);
        Allure.step("Choose Ground shipping and offline payment", () -> {
            checkout.continueToPaymentMethod();
            checkout.selectPaymentMethodAndContinue();
            checkout.continuePaymentInfo();
        });
        Page page = getPage();
        assertThat(page.locator("#checkout-confirm-order-load")).containsText("Apple MacBook Pro");
        BigDecimal total = new CartPage(page).getOrderTotalAmount();
        Assert.assertEquals(total.compareTo(new BigDecimal("3600")), 0, "Unexpected checkout total");
        int orderId;
        // Serialize only the inventory-changing part across parallel test classes.
        synchronized (StoreTest.class) {
            int stock = DatabaseManager.macBookStock();
            OrderSuccessPage success = Allure.step("Confirm order", checkout::confirmOrder);
            Assert.assertTrue(success.isOrderSuccessful());
            orderId = success.getOrderId();
            Assert.assertTrue(orderId > 0);
            DatabaseManager.restoreStock(stock, orderId, email);
            Assert.assertTrue(success.isOrderDetailsLinkVisible());
        }
        Allure.step("Verify order, payment, product, quantity and amounts in SQL Server", () -> {
            DatabaseManager.verifyOrder(orderId, email, total);
        });
        return orderId;
    }

    protected void verifyDetails(int id) {
        assertThat(getPage()).hasURL(java.util.regex.Pattern.compile(".*/orderdetails/" + id + "/?$"));
        assertThat(getPage().locator(".order-number")).containsText(String.valueOf(id));
        assertThat(getPage().locator(".order-details-page")).containsText("Apple MacBook Pro");
        assertThat(getPage().locator(".order-details-page")).containsText("$3,600.00");
        assertThat(getPage().locator(".order-details-page .quantity").last()).containsText("2");
    }
}
