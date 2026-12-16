package com.crave;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a food dish on the Crave menu and provides JDBC CRUD operations.
 */
public class Dish {

    private final int dishId;
    private final String name;
    private final double price;
    private final String mealPeriod;

    public Dish(int dishId, String name, double price, String mealPeriod) {
        this.dishId = dishId;
        this.name = name;
        this.price = price;
        this.mealPeriod = mealPeriod;
    }

    public int getDishId() {
        return dishId;
    }

    public String getName() {
        return name;
    }

    public double getPrice() {
        return price;
    }

    public String getMealPeriod() {
        return mealPeriod;
    }

    /**
     * Retrieves all dishes belonging to a given meal period (Morning, Afternoon, or Night).
     */
    public static List<Dish> getDishesByMealPeriod(String mealPeriod) {
        List<Dish> dishes = new ArrayList<>();
        String sql = "SELECT dish_id, name, price, meal_period FROM dishes WHERE meal_period = ? ORDER BY dish_id";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, mealPeriod);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    dishes.add(new Dish(
                            rs.getInt("dish_id"),
                            rs.getString("name"),
                            rs.getDouble("price"),
                            rs.getString("meal_period")
                    ));
                }
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not load menu: " + e.getMessage());
        }
        return dishes;
    }

    /**
     * Finds a single dish by its ID, or returns null if not found.
     */
    public static Dish getDishById(int dishId) {
        String sql = "SELECT dish_id, name, price, meal_period FROM dishes WHERE dish_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, dishId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new Dish(
                            rs.getInt("dish_id"),
                            rs.getString("name"),
                            rs.getDouble("price"),
                            rs.getString("meal_period")
                    );
                }
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not find dish: " + e.getMessage());
        }
        return null;
    }

    /**
     * Adds a new dish to the database (used by HotelDashboard).
     */
    public static boolean addDish(String name, double price, String mealPeriod) {
        String sql = "INSERT INTO dishes (name, price, meal_period) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name.trim());
            stmt.setDouble(2, price);
            stmt.setString(3, mealPeriod);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not add dish: " + e.getMessage());
            return false;
        }
    }

    /**
     * Updates an existing dish's name, price, and meal period.
     */
    public static boolean updateDish(int dishId, String name, double price, String mealPeriod) {
        String sql = "UPDATE dishes SET name = ?, price = ?, meal_period = ? WHERE dish_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, name.trim());
            stmt.setDouble(2, price);
            stmt.setString(3, mealPeriod);
            stmt.setInt(4, dishId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not update dish: " + e.getMessage());
            return false;
        }
    }

    /**
     * Deletes a dish from the database by its ID.
     */
    public static boolean removeDish(int dishId) {
        String sql = "DELETE FROM dishes WHERE dish_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, dishId);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.out.println("[Database Error] Could not remove dish: " + e.getMessage());
            return false;
        }
    }
}
