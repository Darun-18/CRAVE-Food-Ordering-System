package com.crave;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Manages JDBC connections to the MySQL database.
 * Update DB_USER and DB_PASSWORD below to match your local MySQL setup
 * (or set CRAVE_DB_URL / CRAVE_DB_USER / CRAVE_DB_PASSWORD environment
 * variables).
 */
public class DatabaseConnection {

    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/crave_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "DarunSQL123@123"; // <-- Enter your MySQL password here if needed

    private static String getEnvOrDefault(String envName, String fallback) {
        String value = System.getenv(envName);
        return (value != null && !value.trim().isEmpty()) ? value.trim() : fallback;
    }

    /**
     * Opens and returns a fresh JDBC Connection to MySQL.
     */
    public static Connection getConnection() throws SQLException {
        try {
            // Load the MySQL Connector/J JDBC driver class
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "MySQL JDBC Driver not found! Please place mysql-connector-j-*.jar in the lib/ folder "
                            + "and include it in the classpath (-cp).",
                    e);
        }

        String url = getEnvOrDefault("CRAVE_DB_URL", DEFAULT_URL);
        String user = getEnvOrDefault("CRAVE_DB_USER", DEFAULT_USER);
        String password = getEnvOrDefault("CRAVE_DB_PASSWORD", DEFAULT_PASSWORD);

        return DriverManager.getConnection(url, user, password);
    }

    public static boolean initializeDatabase() {
        try (Connection conn = getConnection()) {
            ensureDefaultAdmin(conn);
            return true;
        } catch (SQLException e) {
            System.out.println("\n[Database Error] Could not connect to MySQL.");
            System.out.println("Details: " + e.getMessage());
            System.out.println("Check that:");
            System.out.println("  1. MySQL Server is running.");
            System.out.println("  2. You ran sql/crave_db.sql to create 'crave_db'.");
            System.out.println("  3. DB_USER and DB_PASSWORD in DatabaseConnection.java are correct.");
            System.out.println("  4. mysql-connector-j-*.jar is included in the -cp classpath.");
            return false;
        }
    }

    /**
     * Inserts a default hotel staff account (admin / admin123) with a hashed
     * password
     * so staff can log in immediately without storing plaintext in SQL.
     */
    private static void ensureDefaultAdmin(Connection conn) throws SQLException {
        String checkSql = "SELECT COUNT(*) FROM admins";
        try (PreparedStatement checkStmt = conn.prepareStatement(checkSql);
                ResultSet rs = checkStmt.executeQuery()) {
            if (rs.next() && rs.getInt(1) == 0) {
                String insertSql = "INSERT INTO admins (username, password_hash) VALUES (?, ?)";
                try (PreparedStatement insertStmt = conn.prepareStatement(insertSql)) {
                    insertStmt.setString(1, "admin");
                    insertStmt.setString(2, PasswordUtil.hashPassword("admin123"));
                    insertStmt.executeUpdate();
                }
            }
        }
    }
}
