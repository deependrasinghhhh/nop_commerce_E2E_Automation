package com.qa.nopcommerce.database;

import com.qa.nopcommerce.config.ConfigReader;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.math.BigDecimal;

/**
 * Thread-safe Database Manager providing pooled JDBC verification and isolated test-data
 * cleanup against the nopCommerce MSSQL database using HikariCP.
 *
 * <p>Requires {@code DB_USER} and {@code DB_PASSWORD} via {@link ConfigReader}; never falls
 * back to hardcoded or empty credentials.</p>
 */
public class DatabaseManager {
    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);
    private static final Set<String> issued = ConcurrentHashMap.newKeySet();

    public static String newCustomerEmail(boolean guest) {
        String email = (guest ? "qa_checkout_" : "nop_qa_") + UUID.randomUUID().toString().replace("-", "") + "@example.com";
        issued.add(email);
        return email;
    }

    public static String newCoupon() {
        String code = "QAE2E_" + UUID.randomUUID().toString().replace("-", "");
        issued.add(code);
        return code;
    }

    private static void verifyDatabase(Connection connection) throws SQLException {
        String expected = ConfigReader.get("qaDbId", "");
        if (expected.isBlank()) {
            try {
                expected = Files.readString(Path.of(".qa-db-id")).trim();
            } catch (java.io.IOException ex) {
                throw new IllegalStateException("Missing QA database identity. Run docker/bootstrap-aut.sh or set QA_DB_ID.", ex);
            }
        }
        try (PreparedStatement stmt = connection.prepareStatement(
                "SELECT database_guid FROM sys.database_recovery_status WHERE database_id=DB_ID() AND DB_NAME()='nopcommerce_db'");
             ResultSet rs = stmt.executeQuery()) {
            if (!rs.next() || !expected.equalsIgnoreCase(rs.getString(1))) {
                throw new IllegalStateException("Database does not match the isolated QA instance");
            }
        }
    }

    public static void requireQaDatabase() {
        try (Connection conn = getConnection()) {
            verifyDatabase(conn);
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot verify QA database identity", ex);
        }
    }

    private static volatile HikariDataSource dataSource;

    private DatabaseManager() {
        // Utility class
    }

    private static String getJdbcUrl() {
        String host = ConfigReader.getDbHost();
        int port = ConfigReader.getDbPort();
        String dbName = ConfigReader.getDbName();
        boolean encrypt = ConfigReader.isDbEncrypt();
        boolean trustCert = ConfigReader.isDbTrustServerCertificate();

        return String.format(
                "jdbc:sqlserver://%s:%d;databaseName=%s;encrypt=%b;trustServerCertificate=%b;loginTimeout=3;",
                host, port, dbName, encrypt, trustCert
        );
    }

    private static synchronized HikariDataSource getDataSource() {
        // Fail fast if required DB credentials are not configured
        String dbUser = ConfigReader.getDbUser();
        String dbPassword = ConfigReader.getDbPassword();

        if (dataSource == null || dataSource.isClosed()) {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(getJdbcUrl());
            config.setUsername(dbUser);
            config.setPassword(dbPassword);
            config.setMaximumPoolSize(5);
            config.setMinimumIdle(1);
            config.setIdleTimeout(30000);
            config.setConnectionTimeout(3000);
            config.setPoolName("nopCommerce-HikariPool");
            config.setDriverClassName("com.microsoft.sqlserver.jdbc.SQLServerDriver");
            dataSource = new HikariDataSource(config);
            log.info("Initialized HikariCP connection pool for {}", config.getJdbcUrl());
        }
        return dataSource;
    }

    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }

    public static synchronized void closePool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            log.info("Closed HikariCP connection pool");
        }
    }

    /**
     * Validates that DB credentials are configured (throws {@link IllegalStateException} if missing)
     * and checks whether the MSSQL instance is reachable.
     */
    public static boolean isDatabaseAccessible() {
        // Ensure missing secrets fail clearly rather than being swallowed
        ConfigReader.getDbUser();
        ConfigReader.getDbPassword();

        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (Exception e) {
            log.warn("MSSQL database instance is currently unreachable at {}: {}", getJdbcUrl(), e.getMessage());
            return false;
        }
    }

    public static boolean customerExists(String email) {
        String sql = "SELECT COUNT(1) AS TotalCount FROM Customer WHERE Email = ? AND Active = 1 AND Deleted = 0";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("TotalCount") > 0;
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database query failed for customerExists", e);
        }
        throw new IllegalStateException("Customer existence query returned no result row");
    }

    public static OptionalInt findCustomerIdByEmail(String email) {
        String sql = "SELECT TOP (1) Id FROM Customer WHERE Email = ? AND Active = 1 AND Deleted = 0 ORDER BY Id DESC";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? OptionalInt.of(rs.getInt("Id")) : OptionalInt.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database query failed for findCustomerIdByEmail", e);
        }
    }

    public static int getCustomerIdByEmail(String email) {
        return findCustomerIdByEmail(email).orElseThrow(() ->
                new IllegalStateException("No active customer found for email " + email));
    }

    // Do not remove the only evidence of an order if compensation cannot be proven.
    private static final java.util.Map<String, Integer> restoredOrders = new ConcurrentHashMap<>();

    /** Snapshot before clicking Confirm. Closing also runs when Playwright cannot read the confirmation. */
    public static StockGuard trackMacBookStock(String email) {
        if (!issued.contains(email) || !email.endsWith("@example.com")) {
            throw new IllegalArgumentException("Unowned checkout");
        }
        String sql = """
                SELECT StockQuantity, COALESCE((SELECT MAX(Id) FROM StockQuantityHistory WHERE ProductId=4), 0)
                FROM Product WHERE Id=4 AND Name='Apple MacBook Pro' AND ManageInventoryMethodId=1
                """;
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            verifyDatabase(conn);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) throw new IllegalStateException("Expected tracked MacBook fixture");
                return new StockGuard(email, rs.getInt(1), rs.getInt(2));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot read stock", ex);
        }
    }

    public static final class StockGuard implements AutoCloseable {
        private final String email;
        private final int before;
        private final int historyId;

        private StockGuard(String email, int before, int historyId) {
            this.email = email;
            this.before = before;
            this.historyId = historyId;
        }

        @Override
        public void close() {
            if (!issued.contains(email)) throw new IllegalStateException("Expired checkout");
            // Match the persisted order independently of the completion page or displayed order number.
            String lookup = """
                    SELECT TOP (2) o.Id FROM [Order] o JOIN Address a ON a.Id=o.BillingAddressId
                    WHERE a.Email=?
                    """;
            // The store caches quantities. Restore the snapshot only for one new, matching stock movement.
            String restore = """
                    UPDATE p SET StockQuantity=? FROM Product p
                    JOIN OrderItem oi ON oi.ProductId=p.Id JOIN [Order] o ON o.Id=oi.OrderId
                    JOIN Address a ON a.Id=o.BillingAddressId
                    JOIN StockQuantityHistory h ON h.ProductId=p.Id
                    WHERE p.Id=4 AND o.Id=? AND a.Email=? AND oi.Quantity=2
                      AND (SELECT COUNT(*) FROM OrderItem WHERE OrderId=o.Id)=1
                      AND h.Id>? AND h.Message LIKE ? AND h.QuantityAdjustment=-2 AND p.StockQuantity=h.StockQuantity
                      AND (SELECT COUNT(*) FROM StockQuantityHistory WHERE ProductId=4 AND Id>?)=1
                    """;
            try (Connection conn = getConnection(); PreparedStatement find = conn.prepareStatement(lookup);
                 PreparedStatement stmt = conn.prepareStatement(restore)) {
                verifyDatabase(conn);
                find.setString(1, email);
                int orderId;
                try (ResultSet rs = find.executeQuery()) {
                    if (!rs.next()) return; // No order committed. Cleanup refuses any late order.
                    orderId = rs.getInt(1);
                    if (rs.next()) throw new IllegalStateException("Ambiguous checkout");
                }
                stmt.setInt(1, before);
                stmt.setInt(2, orderId);
                stmt.setString(3, email);
                stmt.setInt(4, historyId);
                stmt.setString(5, "%#" + orderId);
                stmt.setInt(6, historyId);
                if (stmt.executeUpdate() != 1) throw new IllegalStateException("Unexpected concurrent stock change");
                restoredOrders.put(email, orderId);
            } catch (SQLException ex) {
                throw new IllegalStateException("Stock compensation failed", ex);
            }
        }
    }

    /** Match the actual checkout, including its single line item and the seeded offline payment terms. */
    public static void verifyOrder(int orderId, String email, BigDecimal expectedTotal) {
        String sql = """
                SELECT o.OrderTotal, o.OrderSubtotalInclTax, oi.UnitPriceInclTax, oi.PriceInclTax
                FROM [Order] o JOIN OrderItem oi ON oi.OrderId=o.Id
                JOIN Customer c ON c.Id=o.CustomerId
                JOIN Address a ON a.Id=o.BillingAddressId
                WHERE o.Id=? AND o.Deleted=0 AND o.OrderGuid IS NOT NULL AND a.Email=?
                  AND (c.Email=? OR NULLIF(c.Email,'') IS NULL)
                  AND o.PaymentMethodSystemName='Payments.CheckMoneyOrder'
                  AND o.ShippingMethod='Ground' AND o.OrderShippingInclTax=0
                  AND o.OrderStatusId=10 AND o.PaymentStatusId=10
                  AND oi.Quantity=2 AND oi.ProductId=4
                  AND (SELECT COUNT(*) FROM OrderItem WHERE OrderId=o.Id)=1
                """;
        try (Connection conn = getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, orderId);
            stmt.setString(2, email);
            stmt.setString(3, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next() || rs.getBigDecimal(1).compareTo(expectedTotal) != 0
                        || rs.getBigDecimal(2).compareTo(new BigDecimal("3600")) != 0
                        || rs.getBigDecimal(3).compareTo(new BigDecimal("1800")) != 0
                        || rs.getBigDecimal(4).compareTo(new BigDecimal("3600")) != 0) {
                    throw new AssertionError("Order " + orderId + " does not match the confirmed MacBook order");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Order verification failed", e);
        }
    }

    public static int getShoppingCartItemCount(int customerId) {
        String sql = "SELECT COUNT(1) AS TotalItems FROM ShoppingCartItem WHERE CustomerId = ? AND ShoppingCartTypeId = 1";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("TotalItems");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database query failed for getShoppingCartItemCount", e);
        }
        throw new IllegalStateException("Shopping cart item count query returned no result row");
    }

    /**
     * Returns persisted shopping cart quantity ({@code ShoppingCartTypeId = 1}) for the specified
     * customer and product URL slug, or {@code 0} when no matching row exists.
     */
    public static int getShoppingCartItemQuantity(int customerId, String productSlug) {
        String sql = "SELECT COALESCE(SUM(sci.Quantity), 0) AS TotalQty "
                + "FROM ShoppingCartItem sci "
                + "INNER JOIN UrlRecord u ON u.EntityId = sci.ProductId AND u.EntityName = 'Product' "
                + "WHERE sci.CustomerId = ? AND sci.ShoppingCartTypeId = 1 AND u.Slug = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, customerId);
            stmt.setString(2, productSlug);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("TotalQty");
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database query failed for getShoppingCartItemQuantity", e);
        }
        throw new IllegalStateException("Shopping cart quantity query returned no result row");
    }

    /** Only identities generated in this JVM are eligible. Never expand a match to another account. */
    public static int deleteIsolatedCustomerByEmail(String email) {
        if (email == null || !issued.contains(email) || !email.endsWith("@example.com")) {
            throw new IllegalArgumentException("Refusing cleanup of an unowned customer");
        }
        String customerIdsSql = """
                SELECT c.Id FROM Customer c WITH (UPDLOCK, HOLDLOCK)
                WHERE c.IsSystemAccount=0 AND NOT EXISTS (
                    SELECT 1 FROM Customer_CustomerRole_Mapping m JOIN CustomerRole r ON r.Id=m.CustomerRole_Id
                    WHERE m.Customer_Id=c.Id AND r.SystemName NOT IN ('Guests','Registered'))
                AND (c.Email=? OR (NULLIF(c.Email,'') IS NULL AND (
                    EXISTS (SELECT 1 FROM Address a WHERE a.Id=c.BillingAddress_Id AND a.Email=?)
                    OR EXISTS (SELECT 1 FROM [Order] o JOIN Address a ON a.Id=o.BillingAddressId
                               WHERE o.CustomerId=c.Id AND a.Email=?)
                    OR EXISTS (SELECT 1 FROM CustomerAddresses ca JOIN Address a ON a.Id=ca.Address_Id
                               WHERE ca.Customer_Id=c.Id AND a.Email=?))))
                """;
        String addressIdsSql = "SELECT DISTINCT AddressId FROM ("
                + "SELECT Id AS AddressId FROM Address WHERE Email = ? "
                + "UNION "
                + "SELECT Address_Id AS AddressId FROM CustomerAddresses WHERE Customer_Id = ? "
                + "UNION "
                + "SELECT BillingAddress_Id AS AddressId FROM Customer WHERE Id = ? AND BillingAddress_Id IS NOT NULL "
                + "UNION "
                + "SELECT ShippingAddress_Id AS AddressId FROM Customer WHERE Id = ? AND ShippingAddress_Id IS NOT NULL "
                + "UNION "
                + "SELECT BillingAddressId AS AddressId FROM [Order] WHERE CustomerId = ? "
                + "UNION "
                + "SELECT ShippingAddressId AS AddressId FROM [Order] WHERE CustomerId = ? AND ShippingAddressId IS NOT NULL"
                + ") AS CandidateAddresses";
        String orderIdsSql = "SELECT o.Id, a.Email FROM [Order] o WITH (UPDLOCK, HOLDLOCK) LEFT JOIN Address a ON a.Id=o.BillingAddressId WHERE o.CustomerId = ?";
        String deleteOrderNotesSql = "DELETE FROM OrderNote WHERE OrderId = ?";
        String deleteDiscountHistorySql = "DELETE FROM DiscountUsageHistory WHERE OrderId = ?";
        String deleteGiftCardHistorySql = "DELETE FROM GiftCardUsageHistory WHERE UsedWithOrderId = ?";
        String deleteShipmentsSql = "DELETE FROM Shipment WHERE OrderId = ?";
        String deleteOrderItemsSql = "DELETE FROM OrderItem WHERE OrderId = ?";
        String deleteOrdersSql = "DELETE FROM [Order] WHERE CustomerId = ?";
        String deleteShoppingCartSql = "DELETE FROM ShoppingCartItem WHERE CustomerId = ?";
        String deleteReviewsSql = "DELETE FROM ProductReview WHERE CustomerId = ?";
        String deleteActivityLogSql = "DELETE FROM ActivityLog WHERE CustomerId = ?";
        String deleteLogSql = "DELETE FROM Log WHERE CustomerId = ?";
        String clearCustomerAddressRefsSql = "UPDATE Customer SET BillingAddress_Id = NULL, ShippingAddress_Id = NULL WHERE Id = ?";
        String deleteCustomerAddressesSql = "DELETE FROM CustomerAddresses WHERE Customer_Id = ?";
        String deleteGenericAttributesSql =
                "DELETE FROM GenericAttribute WHERE KeyGroup = 'Customer' AND EntityId = ?";
        String deleteCustomWishlistSql = "DELETE FROM CustomWishlist WHERE CustomerId = ?";
        String deleteCustomerSql = "DELETE FROM Customer WHERE Id = ?";
        String deleteOrphanAddressSql = "DELETE FROM Address WHERE Id = ? " +
                "AND NOT EXISTS (SELECT 1 FROM Customer WHERE BillingAddress_Id = ? OR ShippingAddress_Id = ?) " +
                "AND NOT EXISTS (SELECT 1 FROM CustomerAddresses WHERE Address_Id = ?) " +
                "AND NOT EXISTS (SELECT 1 FROM [Order] WHERE BillingAddressId = ? " +
                "OR PickupAddressId = ? OR ShippingAddressId = ?) " +
                "AND NOT EXISTS (SELECT 1 FROM Affiliate WHERE AddressId = ?)";

        try (Connection connection = getConnection()) {
            verifyDatabase(connection);
            connection.setAutoCommit(false);
            try {
                List<Integer> customerIds = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement(customerIdsSql)) {
                    for (int p = 1; p <= 4; p++) {
                        statement.setString(p, email);
                    }
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            customerIds.add(result.getInt("Id"));
                        }
                    }
                }
                if (customerIds.size() > 1) {
                    throw new IllegalStateException("Ambiguous cleanup target");
                }
                if (customerIds.isEmpty()) {
                    connection.commit();
                    return 0;
                }

                List<Integer> addressIds = new ArrayList<>();
                for (int customerId : customerIds) {
                    try (PreparedStatement statement = connection.prepareStatement(addressIdsSql)) {
                        statement.setString(1, email);
                        for (int p = 2; p <= 6; p++) {
                            statement.setInt(p, customerId);
                        }
                        try (ResultSet result = statement.executeQuery()) {
                            while (result.next()) {
                                int addrId = result.getInt("AddressId");
                                if (!result.wasNull() && !addressIds.contains(addrId)) {
                                    addressIds.add(addrId);
                                }
                            }
                        }
                    }

                    List<Integer> orderIds = new ArrayList<>();
                    try (PreparedStatement statement = connection.prepareStatement(orderIdsSql)) {
                        statement.setInt(1, customerId);
                        try (ResultSet result = statement.executeQuery()) {
                            while (result.next()) {
                                if (!orderIds.isEmpty() || !email.equalsIgnoreCase(result.getString("Email"))) {
                                    throw new IllegalStateException("Unexpected order ownership");
                                }
                                int id = result.getInt("Id");
                                if (!Integer.valueOf(id).equals(restoredOrders.get(email))) {
                                    throw new IllegalStateException("Inventory unresolved. Retaining order " + id);
                                }
                                orderIds.add(id);
                            }
                        }
                    }

                    for (String orderChildSql : List.of(
                            deleteOrderNotesSql, deleteDiscountHistorySql, deleteGiftCardHistorySql,
                            deleteShipmentsSql, deleteOrderItemsSql)) {
                        if (!orderIds.isEmpty()) {
                            try (PreparedStatement statement = connection.prepareStatement(orderChildSql)) {
                                for (int orderId : orderIds) {
                                    statement.setInt(1, orderId);
                                    statement.addBatch();
                                }
                                statement.executeBatch();
                            }
                        }
                    }

                    try (PreparedStatement statement = connection.prepareStatement(deleteOrdersSql)) {
                        statement.setInt(1, customerId);
                        statement.executeUpdate();
                    }
                    for (String customerChildSql : List.of(
                            deleteShoppingCartSql, deleteReviewsSql, deleteActivityLogSql, deleteLogSql,
                            clearCustomerAddressRefsSql, deleteCustomerAddressesSql,
                            deleteGenericAttributesSql, deleteCustomWishlistSql)) {
                        try (PreparedStatement statement = connection.prepareStatement(customerChildSql)) {
                            statement.setInt(1, customerId);
                            statement.executeUpdate();
                        }
                    }
                }

                int deletedCustomers = 0;
                for (int customerId : customerIds) {
                    try (PreparedStatement statement = connection.prepareStatement(deleteCustomerSql)) {
                        statement.setInt(1, customerId);
                        deletedCustomers += statement.executeUpdate();
                    }
                }
                if (!addressIds.isEmpty()) {
                    try (PreparedStatement statement = connection.prepareStatement(deleteOrphanAddressSql)) {
                        for (int addressId : addressIds) {
                            for (int parameter = 1; parameter <= 8; parameter++) {
                                statement.setInt(parameter, addressId);
                            }
                            statement.addBatch();
                        }
                        statement.executeBatch();
                    }
                }

                if (deletedCustomers != 1) {
                    throw new IllegalStateException("Expected to delete exactly one test customer");
                }
                connection.commit();
                restoredOrders.remove(email);
                issued.remove(email);
                log.info("Deleted {} isolated customer record(s) (orphanAddressesChecked={}) for '{}'",
                        deletedCustomers, addressIds.size(), email);
                return deletedCustomers;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database cleanup failed for isolated customer", e);
        }
    }

    public static boolean addressExistsForCustomer(String customerEmail, String address1, String zip) {
        String sql = "SELECT COUNT(1) AS TotalCount FROM Address a " +
                     "INNER JOIN CustomerAddresses ca ON a.Id = ca.Address_Id " +
                     "INNER JOIN Customer c ON c.Id = ca.Customer_Id " +
                     "WHERE c.Email = ? AND a.Address1 = ? AND a.ZipPostalCode = ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, customerEmail);
            stmt.setString(2, address1);
            stmt.setString(3, zip);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("TotalCount") > 0;
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Database query failed for addressExistsForCustomer", e);
        }
        throw new IllegalStateException("Address existence query returned no result row");
    }

    public static void deleteDiscountCouponByCode(String code) {
        if (code == null || !issued.contains(code) || !code.startsWith("QAE2E_")) {
            throw new IllegalArgumentException("Refusing cleanup of an unowned discount");
        }
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement("DELETE FROM Discount WHERE CouponCode=? AND Name=?")) {
            verifyDatabase(conn);
            conn.setAutoCommit(false);
            try {
                stmt.setString(1, code);
                stmt.setString(2, "QA_Automated_Discount_" + code);
                if (stmt.executeUpdate() != 1) {
                    throw new IllegalStateException("Expected exactly one test discount");
                }
                conn.commit();
                issued.remove(code);
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Discount cleanup failed", e);
        }
    }
}
