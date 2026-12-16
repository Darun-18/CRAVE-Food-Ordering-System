package com.crave;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Manages a customer's digital wallet balance in the database.
 */
public class Wallet {

    private final int customerId;
    private double balance;

    public Wallet(int customerId, double balance) {
        this.customerId = customerId;
        this.balance = balance;
    }

    public double getBalance() {
        return balance;
    }

    /**
     * Fetches the latest wallet balance from MySQL.
     */
    public double refreshBalance() {
        String sql = "SELECT balance FROM wallets WHERE customer_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    this.balance = rs.getDouble("balance");
                }
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not fetch wallet balance: " + e.getMessage());
        }
        return this.balance;
    }

    /**
     * Adds money to the customer's wallet and saves it in MySQL.
     */
    public boolean addMoney(double amount) {
        if (amount <= 0) {
            System.out.println("[Error] Amount to add must be greater than Rs. 0.");
            return false;
        }

        String sql = "UPDATE wallets SET balance = balance + ? WHERE customer_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setDouble(1, amount);
            stmt.setInt(2, customerId);
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                refreshBalance();
                return true;
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not add money to wallet: " + e.getMessage());
        }
        return false;
    }

    /**
     * Checks whether the wallet has enough money for an order.
     */
    public boolean hasEnoughBalance(double requiredAmount) {
        refreshBalance();
        return this.balance >= requiredAmount;
    }

    /**
     * Deducts money safely inside an active database transaction.
     * The WHERE clause ensures balance never goes below zero.
     */
    public static boolean deductInTransaction(Connection conn, int customerId, double amount) throws SQLException {
        String sql = "UPDATE wallets SET balance = balance - ? WHERE customer_id = ? AND balance >= ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDouble(1, amount);
            stmt.setInt(2, customerId);
            stmt.setDouble(3, amount);
            return stmt.executeUpdate() == 1;
        }
    }
}
