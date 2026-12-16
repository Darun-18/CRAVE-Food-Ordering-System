package com.crave;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

/**
 * Provides the Hotel / Staff login and management dashboard:
 *   - Add dishes (name, price, meal period)
 *   - View dishes for Morning, Afternoon, and Night
 *   - Edit or remove dishes
 *   - View all customer orders
 */
public class HotelDashboard {

    /**
     * Prompts for staff credentials and opens the Hotel Dashboard if valid.
     */
    public static void start(Scanner scanner) {
        System.out.println("\n================ HOTEL STAFF LOGIN ================");
        System.out.print("Enter staff username : ");
        String username = scanner.nextLine().trim();
        System.out.print("Enter staff password : ");
        String password = scanner.nextLine();

        if (!authenticateAdmin(username, password)) {
            System.out.println("[Access Denied] Invalid hotel staff username or password.");
            return;
        }

        System.out.println("\nWelcome, " + username + "! Logged into Hotel Dashboard.");
        runMenu(scanner);
    }

    private static boolean authenticateAdmin(String username, String plainPassword) {
        if (username.isEmpty() || plainPassword.isEmpty()) {
            return false;
        }

        String sql = "SELECT password_hash FROM admins WHERE username = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, username);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                String storedHash = rs.getString("password_hash");
                return PasswordUtil.verifyPassword(plainPassword, storedHash);
            }
        } catch (SQLException e) {
            System.out.println("[Database Error] Admin login failed: " + e.getMessage());
            return false;
        }
    }

    private static void runMenu(Scanner scanner) {
        while (true) {
            System.out.println("\n================ HOTEL DASHBOARD ==================");
            System.out.println("1. Add New Dish");
            System.out.println("2. View Dishes by Meal Period");
            System.out.println("3. Edit Existing Dish");
            System.out.println("4. Remove Dish");
            System.out.println("5. View All Customer Orders");
            System.out.println("6. Logout");
            System.out.println("===================================================");

            int choice = Main.readInt(scanner, "Choose an option (1-6): ");
            switch (choice) {
                case 1:
                    handleAddDish(scanner);
                    break;
                case 2:
                    handleViewDishes(scanner);
                    break;
                case 3:
                    handleEditDish(scanner);
                    break;
                case 4:
                    handleRemoveDish(scanner);
                    break;
                case 5:
                    Order.printAllOrdersForAdmin();
                    break;
                case 6:
                    System.out.println("Logged out of Hotel Dashboard.");
                    return;
                default:
                    System.out.println("[Invalid Choice] Please enter a number between 1 and 6.");
            }
        }
    }

    private static void handleAddDish(Scanner scanner) {
        System.out.println("\n--- Add a New Dish ---");
        String name = Main.readNonEmpty(scanner, "Dish Name: ");
        double price = Main.readPositiveDouble(scanner, "Price (Rs.): ");
        String mealPeriod = chooseMealPeriod(scanner);

        if (Dish.addDish(name, price, mealPeriod)) {
            System.out.printf("[Success] Added '%s' (Rs. %.2f) to %s menu.%n", name, price, mealPeriod);
        } else {
            System.out.println("[Error] Failed to add dish.");
        }
    }

    private static void handleViewDishes(Scanner scanner) {
        System.out.println("\n--- View Dishes ---");
        System.out.println("1. Morning");
        System.out.println("2. Afternoon");
        System.out.println("3. Night");
        System.out.println("4. All Meal Periods");

        int choice = Main.readInt(scanner, "Select option (1-4): ");
        switch (choice) {
            case 1:
                printDishList("Morning");
                break;
            case 2:
                printDishList("Afternoon");
                break;
            case 3:
                printDishList("Night");
                break;
            case 4:
                printDishList("Morning");
                printDishList("Afternoon");
                printDishList("Night");
                break;
            default:
                System.out.println("[Invalid Choice] Please choose 1 to 4.");
        }
    }

    private static void handleEditDish(Scanner scanner) {
        printDishList("Morning");
        printDishList("Afternoon");
        printDishList("Night");

        int dishId = Main.readInt(scanner, "\nEnter Dish ID to edit: ");
        Dish existing = Dish.getDishById(dishId);
        if (existing == null) {
            System.out.println("[Not Found] No dish exists with ID " + dishId + ".");
            return;
        }

        System.out.printf("Editing '%s' (Current Price: Rs. %.2f, Period: %s)%n",
                existing.getName(), existing.getPrice(), existing.getMealPeriod());

        String newName = Main.readNonEmpty(scanner, "New Dish Name: ");
        double newPrice = Main.readPositiveDouble(scanner, "New Price (Rs.): ");
        String newPeriod = chooseMealPeriod(scanner);

        if (Dish.updateDish(dishId, newName, newPrice, newPeriod)) {
            System.out.println("[Success] Dish #" + dishId + " updated.");
        } else {
            System.out.println("[Error] Could not update dish.");
        }
    }

    private static void handleRemoveDish(Scanner scanner) {
        printDishList("Morning");
        printDishList("Afternoon");
        printDishList("Night");

        int dishId = Main.readInt(scanner, "\nEnter Dish ID to remove: ");
        Dish existing = Dish.getDishById(dishId);
        if (existing == null) {
            System.out.println("[Not Found] No dish exists with ID " + dishId + ".");
            return;
        }

        System.out.print("Are you sure you want to remove '" + existing.getName() + "'? (yes/no): ");
        String confirm = scanner.nextLine().trim().toLowerCase();
        if (!confirm.equals("yes") && !confirm.equals("y")) {
            System.out.println("Removal cancelled.");
            return;
        }

        if (Dish.removeDish(dishId)) {
            System.out.println("[Success] Removed '" + existing.getName() + "'.");
        } else {
            System.out.println("[Error] Could not remove dish.");
        }
    }

    private static String chooseMealPeriod(Scanner scanner) {
        while (true) {
            System.out.println("Select Meal Period:");
            System.out.println("  1. Morning");
            System.out.println("  2. Afternoon");
            System.out.println("  3. Night");
            int choice = Main.readInt(scanner, "Enter choice (1-3): ");
            if (choice == 1) return "Morning";
            if (choice == 2) return "Afternoon";
            if (choice == 3) return "Night";
            System.out.println("[Invalid Choice] Enter 1, 2, or 3.");
        }
    }

    public static void printDishList(String mealPeriod) {
        List<Dish> dishes = Dish.getDishesByMealPeriod(mealPeriod);
        System.out.println("\n--- " + mealPeriod.toUpperCase() + " MENU ---");
        if (dishes.isEmpty()) {
            System.out.println("  (No dishes available for " + mealPeriod + ")");
            return;
        }
        System.out.printf("%-6s %-30s %10s%n", "ID", "Dish Name", "Price");
        System.out.println("------------------------------------------------");
        for (Dish d : dishes) {
            System.out.printf("%-6d %-30s Rs. %6.2f%n", d.getDishId(), d.getName(), d.getPrice());
        }
    }
}
