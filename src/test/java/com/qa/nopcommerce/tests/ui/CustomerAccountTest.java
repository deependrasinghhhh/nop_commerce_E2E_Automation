package com.qa.nopcommerce.tests.ui;

import com.microsoft.playwright.assertions.PlaywrightAssertions;
import com.qa.nopcommerce.annotation.TestCase;
import com.qa.nopcommerce.base.StoreTest;
import com.qa.nopcommerce.pages.storefront.CustomerInfoPage;
import com.qa.nopcommerce.pages.storefront.ProductDetailsPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.UUID;
import java.util.regex.Pattern;

@Epic("Storefront Core")
@Feature("Customer Profile, Address CRUD & Product Reviews")
public class CustomerAccountTest extends StoreTest {

    @Test(groups = {"ui", "customer"})
    @TestCase(value = "TC-CUST-001", requirementId = "REQ-CUST-001")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify customer info page renders personal information fields and persists profile updates")
    public void testCustomerInfoPageRendering() {
        withCustomer(customer -> {
            String email = customer.email();
            navigateTo("/customer/info");
            CustomerInfoPage infoPage = new CustomerInfoPage(getPage());

            PlaywrightAssertions.assertThat(getPage()).hasURL(Pattern.compile(".*customer/info.*"));
            Assert.assertEquals(infoPage.getFirstNameValue(), "Alex", "Expected first name to be Alex");
            Assert.assertEquals(infoPage.getEmailValue(), email, "Expected email to match registered email");

            infoPage.updateName("Alexander", "UpdatedQA");
            getPage().reload();
            infoPage = new CustomerInfoPage(getPage());
            Assert.assertEquals(infoPage.getFirstNameValue(), "Alexander",
                    "Expected updated first name Alexander to persist across reload");
        });
    }

    @Test(groups = {"ui", "customer", "address"})
    @TestCase(value = "TC-CUST-002", requirementId = "REQ-CUST-002")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify customer can create, edit, and delete an address in the Customer Address Book with full cleanup")
    public void testCustomerAddressCreateEditAndDelete() {
        withCustomer(customer -> {
            String email = customer.email();
            String initialStreet = "101 QA Automation Way " + UUID.randomUUID().toString().substring(0, 4);
            String updatedStreet = "202 Updated Suite Blvd " + UUID.randomUUID().toString().substring(0, 4);

            navigateTo("/customer/addresses");
            CustomerInfoPage infoPage = new CustomerInfoPage(getPage());
            PlaywrightAssertions.assertThat(getPage()).hasURL(Pattern.compile(".*customer/addresses.*"));

            infoPage.addNewAddress(
                    "Alex", "CustomerQA", email, "United States of America", "Texas", "Austin",
                    initialStreet, "78701", "5125550199");
            Assert.assertTrue(infoPage.isAddressCardVisible(initialStreet),
                    "Expected initial address card to be visible");

            infoPage.editAddressByStreet(initialStreet, "Washington", "Seattle", updatedStreet, "98101");
            Assert.assertTrue(infoPage.isAddressCardVisible(updatedStreet),
                    "Expected updated address card to be visible");
            Assert.assertTrue(infoPage.addressCardContainsText(updatedStreet, "Seattle"),
                    "Expected updated address to contain Seattle");

            infoPage.deleteAddressByStreet(updatedStreet);
            Assert.assertTrue(infoPage.getNoAddressesText().contains("No addresses"),
                    "Expected no addresses text");
        });
    }

    @Test(groups = {"ui", "customer", "address"})
    @TestCase(value = "TC-CUST-003", requirementId = "REQ-CUST-002")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify deleting a saved customer address removes it from the address book and leaves no residual records")
    public void testDeleteCustomerAddressFromAddressBook() {
        withCustomer(customer -> {
            String email = customer.email();
            String street = "303 Ephemeral Lane " + UUID.randomUUID().toString().substring(0, 4);

            navigateTo("/customer/addresses");
            CustomerInfoPage infoPage = new CustomerInfoPage(getPage());
            infoPage.addNewAddress(
                    "Alex", "CustomerQA", email, "United States of America", "Colorado", "Denver",
                    street, "80202", "3035550144");
            Assert.assertTrue(infoPage.isAddressCardVisible(street), "Expected address card to be visible");

            infoPage.deleteAddressByStreet(street);
            Assert.assertTrue(infoPage.getNoAddressesText().contains("No addresses"),
                    "Expected no addresses text");
        });
    }

    @Test(groups = {"ui", "customer"})
    @TestCase(value = "TC-CUST-004", requirementId = "REQ-CUST-003")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify authenticated customer order history page loads cleanly")
    public void testCustomerOrdersPage() {
        withCustomer(customer -> {
            int id = placeOrder(customer.email(), false);
            navigateTo("/order/history");
            var order = getPage().locator(".order-list .order-item").filter(
                    new com.microsoft.playwright.Locator.FilterOptions().setHasText("Order Number: " + id));
            PlaywrightAssertions.assertThat(order).hasCount(1);
            PlaywrightAssertions.assertThat(order).containsText("Pending");
            PlaywrightAssertions.assertThat(order).containsText(
                    Pattern.compile("Order Date:.*[0-9]{4}"));
            PlaywrightAssertions.assertThat(order).containsText("$3,600.00");
            order.getByText("Details").click();
            verifyDetails(id);
        });
    }

    @Test(groups = {"ui", "customer", "reviews"})
    @TestCase(value = "TC-CUST-005", requirementId = "REQ-CUST-004")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify registered user can submit a product review and verify its rendering on the product page")
    public void testSubmitProductReviewAsRegisteredUser() {
        String reviewTitle = "QA Verified Review " + UUID.randomUUID().toString();
        String reviewBody = "Automated E2E verification of product review submission with isolated customer account.";
        withCustomer(customer -> {
            navigateTo("/build-your-own-computer");
            ProductDetailsPage productPage = new ProductDetailsPage(getPage());
            productPage.openProductReviewsSection();

            productPage.submitProductReview(reviewTitle, reviewBody);

            Assert.assertTrue(productPage.getReviewResultNotificationText().contains("Product review is successfully added"),
                    "Expected review successfully added notification");
            Assert.assertTrue(productPage.isReviewPresent(reviewTitle), "Expected submitted review title in review list");
        });
    }

    @Test(groups = {"ui", "customer", "reviews"})
    @TestCase(value = "TC-CUST-006", requirementId = "REQ-CUST-004")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify unauthenticated guest is blocked from submitting a product review")
    public void testProductReviewBlockedForUnauthenticatedGuest() {
        navigateTo("/build-your-own-computer");
        ProductDetailsPage productPage = new ProductDetailsPage(getPage());
        productPage.openProductReviewsSection();

        Assert.assertTrue(productPage.getReviewValidationErrorText().contains("Only registered users can write reviews"),
                "Expected error message that only registered users can write reviews");
    }
}
