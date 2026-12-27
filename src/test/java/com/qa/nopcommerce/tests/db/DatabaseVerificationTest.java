package com.qa.nopcommerce.tests.db;

import com.microsoft.playwright.Page;
import com.qa.nopcommerce.annotation.TestCase;
import com.qa.nopcommerce.database.DatabaseManager;
import com.qa.nopcommerce.pages.storefront.ProductDetailsPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@Epic("Database & Data Integrity")
@Feature("MSSQL Persistence Verification")
public class DatabaseVerificationTest extends com.qa.nopcommerce.base.StoreTest {

    @Test(groups = {"db"})
    @TestCase(value = "TC-DB-001", requirementId = "REQ-DB-001")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify customer record persists in Customer table")
    public void testCustomerRecordPersistenceInDatabase() {
        withCustomer(customer -> Assert.assertTrue(DatabaseManager.customerExists(customer.email()),
                "Newly registered customer must be active and not deleted"));
    }

    @Test(groups = {"db"})
    @TestCase(value = "TC-DB-002", requirementId = "REQ-DB-002")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Validate a newly confirmed order and its exact order line")
    public void testOrderRecordPersistenceInDatabase() {
        withGuest(email -> placeOrder(email, true));
    }

    @Test(groups = {"db"})
    @TestCase(value = "TC-DB-003", requirementId = "REQ-DB-003")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify adding a product for a unique registered customer persists a cart row in SQL Server")
    public void testCartItemPersistenceInDatabase() {
        withCustomer(customer -> {
            String email = customer.email();
            Page page = getPage();
            int customerId = DatabaseManager.getCustomerIdByEmail(email);
            int baselineCount = DatabaseManager.getShoppingCartItemCount(customerId);
            Assert.assertEquals(baselineCount, 0, "Newly registered customer should have an empty cart");

            navigateTo("/apple-icam");
            ProductDetailsPage productPage = new ProductDetailsPage(page);
            productPage.clickAddToCart();
            Assert.assertTrue(productPage.getNotificationText().contains("The product has been added to your shopping cart"),
                    "Expected successful add-to-cart notification");

            int persistedCount = DatabaseManager.getShoppingCartItemCount(customerId);
            Assert.assertEquals(persistedCount, baselineCount + 1,
                    "Expected the application cart action to persist one ShoppingCartItem row");
            int persistedQty = DatabaseManager.getShoppingCartItemQuantity(customerId, "apple-icam");
            Assert.assertEquals(persistedQty, 1,
                    "Expected ShoppingCartItem quantity=1 for product 'apple-icam' and ShoppingCartTypeId=1");
        });
    }

    @Test(groups = {"db"})
    @TestCase(value = "TC-DB-004", requirementId = "REQ-DB-006")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify database connection executes read-only validation query successfully")
    public void testDatabaseConnectionHealth() {
        try (Connection conn = DatabaseManager.getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT 1");
             ResultSet rs = stmt.executeQuery()) {
            Assert.assertFalse(conn.isClosed(), "Expected open database connection");
            Assert.assertTrue(rs.next(), "Expected validation query to return a row");
            Assert.assertEquals(rs.getInt(1), 1, "Expected SELECT 1 validation query result");
        } catch (SQLException e) {
            Assert.fail("Failed to execute database health check query: " + e.getMessage());
        }
    }

    @Test(groups = {"db"})
    @TestCase(value = "TC-DB-005", requirementId = "REQ-DB-005")
    public void testAddressPersistence() {
        withCustomer(customer -> {
            navigateTo("/customer/addresses");
            var info = new com.qa.nopcommerce.pages.storefront.CustomerInfoPage(getPage());
            info.addNewAddress("Alex", "CustomerQA", customer.email(), "United States of America",
                    "Texas", "Austin", "123 Persistence Way", "78701", "5125550199");
            Assert.assertTrue(info.isAddressCardVisible("123 Persistence Way"));
            Assert.assertTrue(DatabaseManager.addressExistsForCustomer(customer.email(), "123 Persistence Way", "78701"));
        });
    }
}
