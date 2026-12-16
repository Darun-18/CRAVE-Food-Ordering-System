-- ============================================================================
-- Crave Food Ordering System - MySQL Database Setup Script
-- ============================================================================
-- Run this script in MySQL Workbench or MySQL Command Line Client:
--   SOURCE path/to/crave_db.sql;
-- ============================================================================

CREATE DATABASE IF NOT EXISTS crave_db;
USE crave_db;

-- 1. Customers table: stores username and salted SHA-256 password hash
CREATE TABLE IF NOT EXISTS customers (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Wallets table: 1-to-1 wallet balance linked to each customer
CREATE TABLE IF NOT EXISTS wallets (
    wallet_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL UNIQUE,
    balance DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customers(customer_id) ON DELETE CASCADE
);

-- 3. Hotel Admins table: stores authorized hotel staff login credentials
--    Note: The default admin account (admin / admin123) is automatically
--    created with a salted SHA-256 hash when the Java app starts for the first time.
CREATE TABLE IF NOT EXISTS admins (
    admin_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. Dishes table: stores food items, prices, and meal periods
CREATE TABLE IF NOT EXISTS dishes (
    dish_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    meal_period ENUM('Morning', 'Afternoon', 'Night') NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 5. Orders table: stores order header (customer, total price, and order time)
CREATE TABLE IF NOT EXISTS orders (
    order_id INT AUTO_INCREMENT PRIMARY KEY,
    customer_id INT NOT NULL,
    meal_period VARCHAR(20) NOT NULL,
    total_price DECIMAL(10, 2) NOT NULL,
    order_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customers(customer_id) ON DELETE CASCADE
);

-- 6. Order Items table: stores each dish and quantity inside an order
CREATE TABLE IF NOT EXISTS order_items (
    order_item_id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    dish_id INT NULL,
    dish_name VARCHAR(100) NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    quantity INT NOT NULL,
    subtotal DECIMAL(10, 2) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    FOREIGN KEY (dish_id) REFERENCES dishes(dish_id) ON DELETE SET NULL
);

-- ============================================================================
-- Sample Seed Dishes (Inserted only if the dishes table is empty)
-- ============================================================================
INSERT INTO dishes (name, price, meal_period)
SELECT * FROM (
    SELECT 'Masala Dosa' AS name, 80.00 AS price, 'Morning' AS meal_period
    UNION ALL SELECT 'Idli Vada Combo', 60.00, 'Morning'
    UNION ALL SELECT 'Aloo Paratha with Curd', 90.00, 'Morning'
    UNION ALL SELECT 'Filter Coffee', 35.00, 'Morning'
    UNION ALL SELECT 'Veg Biryani', 180.00, 'Afternoon'
    UNION ALL SELECT 'South Indian Meals', 150.00, 'Afternoon'
    UNION ALL SELECT 'Paneer Butter Masala & Naan', 220.00, 'Afternoon'
    UNION ALL SELECT 'Fresh Lime Soda', 45.00, 'Afternoon'
    UNION ALL SELECT 'Margherita Pizza', 240.00, 'Night'
    UNION ALL SELECT 'Chicken Fried Rice', 190.00, 'Night'
    UNION ALL SELECT 'Butter Chicken & Roti', 260.00, 'Night'
    UNION ALL SELECT 'Chocolate Brownie', 110.00, 'Night'
) AS seed_data
WHERE NOT EXISTS (SELECT 1 FROM dishes LIMIT 1);
