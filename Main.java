package com.crave;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Entry point and console interface for the Crave Food Ordering System.
 */
public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("==================================================");
        System.out.println("      WELCOME TO CRAVE - FOOD ORDERING SYSTEM");
        System.out.println("==================================================");

        // Verify MySQL connection and seed default admin if needed
        if (!DatabaseConnection.initializeDatabase()) {
            System.out.println("\nFix the database configuration and restart Crave.");
            scanner.close();
            return;
        }

        while (true) {
            System.out.println("\n=================== MAIN MENU ====================");
            System.out.println("1. Customer Register");
            System.out.println("2. Customer Login");
            System.out.println("3. Hotel / Admin Login");
            System.out.println("4. Exit");
            System.out.println("==================================================");

            int choice = readInt(scanner, "Choose an option (1-4): ");
            switch (choice) {
                case 1:
                    handleCustomerRegister(scanner);
                    break;
                case 2:
                    handleCustomerLogin(scanner);
                    break;
                case 3:
                    HotelDashboard.start(scanner);
                    break;
                case 4:
                    System.out.println("Thank you for using Crave. Goodbye!");
                    scanner.close();
                    return;
                default:
                    System.out.println("[Invalid Choice] Please enter a number from 1 to 4.");
            }
        }
    }

    private static void handleCustomerRegister(Scanner scanner) {
        System.out.println("\n--- Customer Registration ---");
        String username = readNonEmpty(scanner, "Choose Username : ");
        String password = readNonEmpty(scanner, "Choose Password (min 4 chars): ");

        Customer customer = Customer.register(username, password);
        if (customer != null) {
            System.out.println("[Success] Account created for '" + customer.getUsername() + "'!");
            System.out.println("You can now log in from the Main Menu.");
        }
    }

    private static void handleCustomerLogin(Scanner scanner) {
        System.out.println("\n--- Customer Login ---");
        String username = readNonEmpty(scanner, "Username : ");
        String password = readNonEmpty(scanner, "Password : ");

        Customer customer = Customer.login(username, password);
        if (customer != null) {
            System.out.println("\nWelcome back, " + customer.getUsername() + "!");
            runCustomerSession(scanner, customer);
        }
    }

    /**
     * Runs the interactive customer menu after login.
     * Supports automatic system time OR a custom time for testing meal menus.
     */
    private static void runCustomerSession(Scanner scanner, Customer customer) {
        boolean useCustomTime = false;
        LocalTime customTime = null;

        while (true) {
            LocalTime activeTime = useCustomTime ? customTime : MealPeriodUtil.getCurrentTime();
            String mealPeriod = MealPeriodUtil.getMealPeriod(activeTime);
            String timeSource = useCustomTime ? "Custom Time" : "System Time";

            System.out.println("\n================ CUSTOMER PORTAL =================");
            System.out.printf("User         : %s%n", customer.getUsername());
            System.out.printf("Wallet       : Rs. %.2f%n", customer.getWallet().refreshBalance());
            System.out.printf("Active Time  : %s (%s) -> [%s Menu]%n",
                    MealPeriodUtil.formatTime(activeTime), timeSource, mealPeriod);
            System.out.println("--------------------------------------------------");
            System.out.println("1. View " + mealPeriod + " Menu & Place Order");
            System.out.println("2. Set Custom Time / Switch Back to Current Time");
            System.out.println("3. Wallet (View Balance & Add Money)");
            System.out.println("4. View My Order History");
            System.out.println("5. Logout");
            System.out.println("==================================================");

            int choice = readInt(scanner, "Choose an option (1-5): ");
            switch (choice) {
                case 1:
                    handleOrdering(scanner, customer, mealPeriod);
                    break;
                case 2:
                    LocalTime selected = handleTimeSelection(scanner);
                    if (selected == null) {
                        useCustomTime = false;
                        customTime = null;
                    } else {
                        useCustomTime = true;
                        customTime = selected;
                    }
                    break;
                case 3:
                    handleWalletMenu(scanner, customer.getWallet());
                    break;
                case 4:
                    Order.printCustomerOrderHistory(customer.getCustomerId());
                    break;
                case 5:
                    System.out.println("Logged out. Returning to Main Menu.");
                    return;
                default:
                    System.out.println("[Invalid Choice] Please enter a number from 1 to 5.");
            }
        }
    }

    /**
     * Lets the customer switch between Java's current system time and a custom time
     * so they can test how Morning, Afternoon, and Night menus change.
     * Returns null when the user chooses system current time.
     */
    private static LocalTime handleTimeSelection(Scanner scanner) {
        System.out.println("\n--- Time Selection ---");
        System.out.println("Meal Schedule:");
        System.out.println("  Morning   : 05:00 - 11:59");
        System.out.println("  Afternoon : 12:00 - 17:59");
        System.out.println("  Night     : 18:00 - 04:59");
        System.out.println("1. Use Current System Time (" + MealPeriodUtil.formatTime(MealPeriodUtil.getCurrentTime()) + ")");
        System.out.println("2. Enter a Custom Time (24-hour format HH:mm, e.g. 09:30, 14:00, 21:15)");

        while (true) {
            int option = readInt(scanner, "Choose (1-2): ");
            if (option == 1) {
                System.out.println("[Updated] Switched back to live system time.");
                return null;
            } else if (option == 2) {
                while (true) {
                    System.out.print("Enter custom time (HH:mm): ");
                    String input = scanner.nextLine();
                    LocalTime parsed = MealPeriodUtil.parseCustomTime(input);
                    if (parsed != null) {
                        String period = MealPeriodUtil.getMealPeriod(parsed);
                        System.out.println("[Updated] Custom time set to "
                                + MealPeriodUtil.formatTime(parsed) + " (" + period + " Menu).");
                        return parsed;
                    }
                    System.out.println("[Invalid Format] Please use HH:mm (for example: 08:45, 13:30, or 20:00).");
                }
            }
            System.out.println("[Invalid Choice] Please enter 1 or 2.");
        }
    }

    /**
     * Displays dishes for the active meal period and allows selecting quantities
     * and paying via the customer's wallet.
     */
    private static void handleOrdering(Scanner scanner, Customer customer, String mealPeriod) {
        List<Dish> menu = Dish.getDishesByMealPeriod(mealPeriod);
        if (menu.isEmpty()) {
            System.out.println("\n[Empty Menu] No dishes are currently available for " + mealPeriod + ".");
            return;
        }

        List<Order.OrderItem> cart = new ArrayList<>();

        while (true) {
            HotelDashboard.printDishList(mealPeriod);
            if (!cart.isEmpty()) {
                double runningTotal = 0;
                System.out.println("\nCurrent Selection:");
                for (Order.OrderItem item : cart) {
                    System.out.printf("  - %s x%d = Rs. %.2f%n",
                            item.getDish().getName(), item.getQuantity(), item.getSubtotal());
                    runningTotal += item.getSubtotal();
                }
                System.out.printf("  Running Total: Rs. %.2f%n", runningTotal);
            }

            System.out.println("\nEnter a Dish ID to add it to your order (or 0 to checkout / -1 to cancel): ");
            int dishId = readInt(scanner, "Dish ID: ");

            if (dishId == -1) {
                System.out.println("Order cancelled.");
                return;
            }
            if (dishId == 0) {
                if (cart.isEmpty()) {
                    System.out.println("[Notice] You have not selected any dishes yet.");
                    continue;
                }
                break;
            }

            // Ensure the selected dish belongs to the active meal period menu
            Dish selectedDish = findDishInList(menu, dishId);
            if (selectedDish == null) {
                System.out.println("[Not Available] Dish ID " + dishId + " is not in the " + mealPeriod + " menu.");
                continue;
            }

            int quantity = readInt(scanner, "Enter quantity for " + selectedDish.getName() + ": ");
            if (quantity <= 0) {
                System.out.println("[Error] Quantity must be at least 1.");
                continue;
            }

            addOrMergeCartItem(cart, selectedDish, quantity);
            System.out.printf("[Added] %s x%d added to your order.%n", selectedDish.getName(), quantity);

            System.out.print("Add another dish? (yes/no): ");
            String more = scanner.nextLine().trim().toLowerCase();
            if (more.equals("no") || more.equals("n")) {
                break;
            }
        }

        // Confirm and pay using Wallet
        double total = 0;
        for (Order.OrderItem item : cart) {
            total += item.getSubtotal();
        }
        System.out.printf("%nOrder Total: Rs. %.2f | Wallet Balance: Rs. %.2f%n",
                total, customer.getWallet().refreshBalance());
        System.out.print("Confirm and pay with Wallet? (yes/no): ");
        String confirm = scanner.nextLine().trim().toLowerCase();
        if (!confirm.equals("yes") && !confirm.equals("y")) {
            System.out.println("Order was not placed.");
            return;
        }

        Order placedOrder = Order.placeOrder(customer, mealPeriod, cart);
        if (placedOrder != null) {
            placedOrder.printOrderSummary(customer.getWallet().getBalance());
        }
    }

    private static Dish findDishInList(List<Dish> menu, int dishId) {
        for (Dish d : menu) {
            if (d.getDishId() == dishId) {
                return d;
            }
        }
        return null;
    }

    private static void addOrMergeCartItem(List<Order.OrderItem> cart, Dish dish, int qty) {
        for (int i = 0; i < cart.size(); i++) {
            Order.OrderItem existing = cart.get(i);
            if (existing.getDish().getDishId() == dish.getDishId()) {
                cart.set(i, new Order.OrderItem(dish, existing.getQuantity() + qty));
                return;
            }
        }
        cart.add(new Order.OrderItem(dish, qty));
    }

    private static void handleWalletMenu(Scanner scanner, Wallet wallet) {
        while (true) {
            System.out.println("\n------------------ MY WALLET ---------------------");
            System.out.printf("Current Balance : Rs. %.2f%n", wallet.refreshBalance());
            System.out.println("1. Add Money to Wallet");
            System.out.println("2. Back to Customer Portal");
            int choice = readInt(scanner, "Choose (1-2): ");
            if (choice == 1) {
                double amount = readPositiveDouble(scanner, "Enter amount to add (Rs.): ");
                if (wallet.addMoney(amount)) {
                    System.out.printf("[Success] Rs. %.2f added! New Balance: Rs. %.2f%n",
                            amount, wallet.getBalance());
                }
            } else if (choice == 2) {
                return;
            } else {
                System.out.println("[Invalid Choice] Please choose 1 or 2.");
            }
        }
    }

    // ==================== SAFE INPUT HELPER METHODS ====================

    public static int readInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid whole number.");
            }
        }
    }

    public static double readPositiveDouble(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(line);
                if (value > 0) {
                    return value;
                }
                System.out.println("[Invalid Input] Amount must be greater than 0.");
            } catch (NumberFormatException e) {
                System.out.println("[Invalid Input] Please enter a valid number (example: 150 or 99.50).");
            }
        }
    }

    public static String readNonEmpty(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            if (!line.isEmpty()) {
                return line;
            }
            System.out.println("[Invalid Input] This field cannot be empty.");
        }
    }
}
