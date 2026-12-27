package com.qa.nopcommerce.checks;

import com.qa.nopcommerce.base.StoreTest;
import com.qa.nopcommerce.database.DatabaseManager;
import com.qa.nopcommerce.pages.storefront.CheckoutPage;
import com.qa.nopcommerce.pages.storefront.OrderSuccessPage;
import org.testng.Assert;
import org.testng.annotations.Test;

/** Opt-in fixture test against the isolated store. Run separately from catalog evidence. */
public class InventoryRecoveryCheck extends StoreTest {
    private static final class LostConfirmation extends RuntimeException {}

    @Override
    protected CheckoutPage enterBilling(String email, boolean guest) {
        super.enterBilling(email, guest);
        return new CheckoutPage(getPage()) {
            @Override
            public OrderSuccessPage confirmOrder() {
                Assert.assertTrue(super.confirmOrder().isOrderSuccessful());
                throw new LostConfirmation(); // Simulate losing the page before reading the order number.
            }
        };
    }

    private int stockQuantity() throws java.sql.SQLException {
        try (var connection = DatabaseManager.getConnection();
             var statement = connection.prepareStatement("SELECT StockQuantity FROM Product WHERE Id=4");
             var result = statement.executeQuery()) {
            Assert.assertTrue(result.next());
            return result.getInt(1);
        }
    }

    @Test
    public void restoresStockAfterLostConfirmation() throws java.sql.SQLException {
        DatabaseManager.requireQaDatabase();
        int before = stockQuantity();
        withGuest(email -> {
            var failure = Assert.expectThrows(LostConfirmation.class, () -> placeOrder(email, true));
            Assert.assertEquals(failure.getSuppressed().length, 0, "Stock compensation failed");
        });
        Assert.assertEquals(stockQuantity(), before);
    }
}
