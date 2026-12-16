package com.crave;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Represents a Crave customer and handles registration and login via JDBC.
 */
public class Customer {

    private final int customerId;
    private final String username;
    private final Wallet wallet;

    public Customer(int customerId, String username, Wallet wallet) {
        this.customerId = customerId;
        this.username = username;
        this.wallet = wallet;
    }

    public int getCustomerId() {
        return customerId;
    }

    public String getUsername() {
        return username;
    }

    public Wallet getWallet() {
        return wallet;
    }

    /**
     * Registers a new customer and creates an empty wallet (balance = 0.00).
     * Returns the new Customer object, or null if registration failed.
     */
    public static Customer register(String username, String plainPassword) {
        if (username == null || username.trim().isEmpty()) {
            System.out.println("[Error] Username cannot be empty.");
            return null;
        }
        if (plainPassword == null || plainPassword.length() < 4) {
            System.out.println("[Error] Password must be at least 4 characters long.");
            return null;
        }

        String cleanUsername = username.trim();
        String checkSql = "SELECT customer_id FROM customers WHERE username = ?";
        String insertCustomerSql = "INSERT INTO customers (username, password_hash) VALUES (?, ?)";
        String insertWalletSql = "INSERT INTO wallets (customer_id, balance) VALUES (?, 0.00)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            // Check if username is already taken
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
                checkStmt.setString(1, cleanUsername);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next()) {
                        System.out.println("[Error] Username '" + cleanUsername + "' is already taken.");
                        return null;
                    }
                }
            }

            conn.setAutoCommit(false);
            try {
                int newCustomerId;
                String hashedPassword = PasswordUtil.hashPassword(plainPassword);

                try (PreparedStatement custStmt = conn.prepareStatement(insertCustomerSql, Statement.RETURN_GENERATED_KEYS)) {
                    custStmt.setString(1, cleanUsername);
                    custStmt.setString(2, hashedPassword);
                    custStmt.executeUpdate();

                    try (ResultSet keys = custStmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            conn.rollback();
                            System.out.println("[Error] Could not retrieve new customer ID.");
                            return null;
                        }
                        newCustomerId = keys.getInt(1);
                    }
                }

                try (PreparedStatement walletStmt = conn.prepareStatement(insertWalletSql)) {
                    walletStmt.setInt(1, newCustomerId);
                    walletStmt.executeUpdate();
                }

                conn.commit();
                return new Customer(newCustomerId, cleanUsername, new Wallet(newCustomerId, 0.00));
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Registration failed: " + e.getMessage());
            return null;
        }
    }

    /**
     * Authenticates a customer using username and password.
     * Returns the logged-in Customer, or null if credentials do not match.
     */
    public static Customer login(String username, String plainPassword) {
        if (username == null || username.trim().isEmpty() || plainPassword == null) {
            System.out.println("[Error] Please enter both username and password.");
            return null;
        }

        String sql = "SELECT c.customer_id, c.username, c.password_hash, IFNULL(w.balance, 0.00) AS balance "
                + "FROM customers c LEFT JOIN wallets w ON c.customer_id = w.customer_id "
                + "WHERE c.username = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, username.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    System.out.println("[Login Failed] Invalid username or password.");
                    return null;
                }

                String storedHash = rs.getString("password_hash");
                if (!PasswordUtil.verifyPassword(plainPassword, storedHash)) {
                    System.out.println("[Login Failed] Invalid username or password.");
                    return null;
                }

                int customerId = rs.getInt("customer_id");
                String dbUsername = rs.getString("username");
                double balance = rs.getDouble("balance");

                return new Customer(customerId, dbUsername, new Wallet(customerId, balance));
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Login failed: " + e.getMessage());
            return null;
        }
    }
}
