package com.crave;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Represents a customer food order and saves order details and order items
 * to MySQL while deducting payment from the customer's wallet.
 */
public class Order {

    /**
     * Simple helper class representing one dish line inside an order.
     */
    public static class OrderItem {
        private final Dish dish;
        private final int quantity;

        public OrderItem(Dish dish, int quantity) {
            this.dish = dish;
            this.quantity = quantity;
        }

        public Dish getDish() {
            return dish;
        }

        public int getQuantity() {
            return quantity;
        }

        public double getSubtotal() {
            return dish.getPrice() * quantity;
        }
    }

    private final int orderId;
    private final String customerUsername;
    private final String mealPeriod;
    private final List<OrderItem> items;
    private final double totalPrice;
    private final LocalDateTime orderTime;

    public Order(int orderId, String customerUsername, String mealPeriod,
                 List<OrderItem> items, double totalPrice, LocalDateTime orderTime) {
        this.orderId = orderId;
        this.customerUsername = customerUsername;
        this.mealPeriod = mealPeriod;
        this.items = items;
        this.totalPrice = totalPrice;
        this.orderTime = orderTime;
    }

    /**
     * Checks wallet balance, deducts payment, and saves the order + items in one transaction.
     * Returns the confirmed Order, or null if balance is insufficient or an error occurs.
     */
    public static Order placeOrder(Customer customer, String mealPeriod, List<OrderItem> items) {
        if (items == null || items.isEmpty()) {
            System.out.println("[Error] Cannot place an empty order.");
            return null;
        }

        double totalPrice = 0.0;
        for (OrderItem item : items) {
            totalPrice += item.getSubtotal();
        }

        Wallet wallet = customer.getWallet();
        if (!wallet.hasEnoughBalance(totalPrice)) {
            double currentBalance = wallet.getBalance();
            System.out.println("\n--------------------------------------------------");
            System.out.println("  PAYMENT FAILED: Insufficient Wallet Balance!");
            System.out.printf("  Order Total     : Rs. %.2f%n", totalPrice);
            System.out.printf("  Wallet Balance  : Rs. %.2f%n", currentBalance);
            System.out.printf("  Shortfall       : Rs. %.2f%n", totalPrice - currentBalance);
            System.out.println("  Please add money to your wallet and try again.");
            System.out.println("--------------------------------------------------");
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        String insertOrderSql = "INSERT INTO orders (customer_id, meal_period, total_price, order_time) VALUES (?, ?, ?, ?)";
        String insertItemSql = "INSERT INTO order_items (order_id, dish_id, dish_name, unit_price, quantity, subtotal) "
                + "VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Step 1: Deduct money from wallet
                boolean paid = Wallet.deductInTransaction(conn, customer.getCustomerId(), totalPrice);
                if (!paid) {
                    conn.rollback();
                    System.out.println("[Payment Failed] Insufficient wallet balance.");
                    return null;
                }

                // Step 2: Insert order header
                int orderId;
                try (PreparedStatement orderStmt = conn.prepareStatement(insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                    orderStmt.setInt(1, customer.getCustomerId());
                    orderStmt.setString(2, mealPeriod);
                    orderStmt.setDouble(3, totalPrice);
                    orderStmt.setTimestamp(4, Timestamp.valueOf(now));
                    orderStmt.executeUpdate();

                    try (ResultSet keys = orderStmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            conn.rollback();
                            System.out.println("[Error] Could not generate order ID.");
                            return null;
                        }
                        orderId = keys.getInt(1);
                    }
                }

                // Step 3: Insert each ordered dish and quantity
                try (PreparedStatement itemStmt = conn.prepareStatement(insertItemSql)) {
                    for (OrderItem item : items) {
                        itemStmt.setInt(1, orderId);
                        itemStmt.setInt(2, item.getDish().getDishId());
                        itemStmt.setString(3, item.getDish().getName());
                        itemStmt.setDouble(4, item.getDish().getPrice());
                        itemStmt.setInt(5, item.getQuantity());
                        itemStmt.setDouble(6, item.getSubtotal());
                        itemStmt.addBatch();
                    }
                    itemStmt.executeBatch();
                }

                conn.commit();
                wallet.refreshBalance();
                return new Order(orderId, customer.getUsername(), mealPeriod, items, totalPrice, now);
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not place order: " + e.getMessage());
            return null;
        }
    }

    /**
     * Prints a formatted order summary receipt in the console.
     */
    public void printOrderSummary(double remainingBalance) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a");
        System.out.println("\n==================================================");
        System.out.println("              CRAVE - ORDER SUMMARY");
        System.out.println("==================================================");
        System.out.println("Order ID      : #" + orderId);
        System.out.println("Customer      : " + customerUsername);
        System.out.println("Meal Period   : " + mealPeriod);
        System.out.println("Order Time    : " + orderTime.format(fmt));
        System.out.println("--------------------------------------------------");
        System.out.printf("%-24s %4s %10s %10s%n", "Item", "Qty", "Price", "Subtotal");
        System.out.println("--------------------------------------------------");
        for (OrderItem item : items) {
            System.out.printf("%-24s %4d %10.2f %10.2f%n",
                    truncate(item.getDish().getName(), 24),
                    item.getQuantity(),
                    item.getDish().getPrice(),
                    item.getSubtotal());
        }
        System.out.println("--------------------------------------------------");
        System.out.printf("TOTAL PAID (Wallet)     : Rs. %.2f%n", totalPrice);
        System.out.printf("REMAINING WALLET BAL.   : Rs. %.2f%n", remainingBalance);
        System.out.println("==================================================");
    }

    /**
     * Displays all past orders for a specific customer.
     */
    public static void printCustomerOrderHistory(int customerId) {
        String orderSql = "SELECT order_id, meal_period, total_price, order_time "
                + "FROM orders WHERE customer_id = ? ORDER BY order_time DESC";
        String itemSql = "SELECT dish_name, quantity, subtotal FROM order_items WHERE order_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement orderStmt = conn.prepareStatement(orderSql)) {

            orderStmt.setInt(1, customerId);
            try (ResultSet rs = orderStmt.executeQuery()) {
                boolean hasOrders = false;
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a");

                System.out.println("\n================ YOUR ORDER HISTORY ================");
                while (rs.next()) {
                    hasOrders = true;
                    int oid = rs.getInt("order_id");
                    String period = rs.getString("meal_period");
                    double total = rs.getDouble("total_price");
                    LocalDateTime time = rs.getTimestamp("order_time").toLocalDateTime();

                    System.out.printf("Order #%d | %s | %s | Total: Rs. %.2f%n",
                            oid, period, time.format(fmt), total);

                    try (PreparedStatement itemStmt = conn.prepareStatement(itemSql)) {
                        itemStmt.setInt(1, oid);
                        try (ResultSet irs = itemStmt.executeQuery()) {
                            while (irs.next()) {
                                System.out.printf("   - %s x%d (Rs. %.2f)%n",
                                        irs.getString("dish_name"),
                                        irs.getInt("quantity"),
                                        irs.getDouble("subtotal"));
                            }
                        }
                    }
                }
                if (!hasOrders) {
                    System.out.println("You have not placed any orders yet.");
                }
                System.out.println("====================================================");
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not load order history: " + e.getMessage());
        }
    }

    /**
     * Displays all customer orders for the Hotel Dashboard.
     */
    public static void printAllOrdersForAdmin() {
        String sql = "SELECT o.order_id, c.username, o.meal_period, o.total_price, o.order_time "
                + "FROM orders o JOIN customers c ON o.customer_id = c.customer_id "
                + "ORDER BY o.order_time DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            boolean any = false;
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy hh:mm a");
            System.out.println("\n================ ALL CUSTOMER ORDERS ================");
            while (rs.next()) {
                any = true;
                System.out.printf("Order #%d | Customer: %-12s | %-9s | Rs. %-8.2f | %s%n",
                        rs.getInt("order_id"),
                        rs.getString("username"),
                        rs.getString("meal_period"),
                        rs.getDouble("total_price"),
                        rs.getTimestamp("order_time").toLocalDateTime().format(fmt));
            }
            if (!any) {
                System.out.println("No orders placed yet.");
            }
            System.out.println("=====================================================");
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not load orders: " + e.getMessage());
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }
}
