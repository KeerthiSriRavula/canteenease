-- ============================================================================
-- CanteenEase Embedded Database Schema & Seed Data (H2 in MySQL Mode)
-- Executed automatically on startup when using the password-free H2 mode.
-- ============================================================================

CREATE TABLE IF NOT EXISTS users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    student_registration_number VARCHAR(40) NULL,
    department VARCHAR(80) NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'STUDENT',
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_users_role CHECK (role IN ('STUDENT', 'STAFF')),
    CONSTRAINT chk_users_status CHECK (account_status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE IF NOT EXISTS food_categories (
    category_id INT AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(60) NOT NULL UNIQUE,
    description VARCHAR(255) NULL
);

CREATE TABLE IF NOT EXISTS food_items (
    item_id INT AUTO_INCREMENT PRIMARY KEY,
    item_name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    category_id INT NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    image_path VARCHAR(255) NOT NULL DEFAULT 'assets/images/default-food.svg',
    availability_status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    is_popular BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_food_items_category
        FOREIGN KEY (category_id) REFERENCES food_categories(category_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT chk_food_price_positive CHECK (price > 0),
    CONSTRAINT chk_food_avail CHECK (availability_status IN ('AVAILABLE', 'UNAVAILABLE'))
);

CREATE TABLE IF NOT EXISTS orders (
    order_id INT AUTO_INCREMENT(101) PRIMARY KEY,
    order_code VARCHAR(30) NULL UNIQUE,
    student_id INT NOT NULL,
    order_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    total_amount DECIMAL(10, 2) NOT NULL,
    order_status VARCHAR(20) NOT NULL DEFAULT 'RECEIVED',
    payment_method VARCHAR(30) NOT NULL DEFAULT 'PAY_AT_COUNTER',
    payment_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_orders_student
        FOREIGN KEY (student_id) REFERENCES users(user_id)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT chk_order_total_positive CHECK (total_amount > 0),
    CONSTRAINT chk_order_status CHECK (order_status IN ('RECEIVED', 'PREPARING', 'READY', 'COLLECTED', 'CANCELLED')),
    CONSTRAINT chk_payment_status CHECK (payment_status IN ('PENDING', 'PAID'))
);

CREATE TABLE IF NOT EXISTS order_items (
    order_item_id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    item_id INT NULL,
    item_name VARCHAR(120) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(10, 2) NOT NULL,
    subtotal DECIMAL(10, 2) NOT NULL,
    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(order_id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_order_items_food
        FOREIGN KEY (item_id) REFERENCES food_items(item_id)
        ON DELETE SET NULL
        ON UPDATE CASCADE,
    CONSTRAINT chk_order_item_qty_positive CHECK (quantity > 0),
    CONSTRAINT chk_order_item_price_positive CHECK (unit_price > 0),
    CONSTRAINT chk_order_item_subtotal_positive CHECK (subtotal > 0)
);

-- Seed Food Categories (idempotent)
INSERT INTO food_categories (category_name, description)
SELECT 'Breakfast', 'Fresh morning tiffin items served hot until 11:00 AM'
WHERE NOT EXISTS (SELECT 1 FROM food_categories WHERE category_name = 'Breakfast');

INSERT INTO food_categories (category_name, description)
SELECT 'Lunch', 'Wholesome midday meals, rice bowls, and thalis'
WHERE NOT EXISTS (SELECT 1 FROM food_categories WHERE category_name = 'Lunch');

INSERT INTO food_categories (category_name, description)
SELECT 'Snacks', 'Quick evening bites and bakery puffs'
WHERE NOT EXISTS (SELECT 1 FROM food_categories WHERE category_name = 'Snacks');

INSERT INTO food_categories (category_name, description)
SELECT 'Beverages', 'Hot chai, cold coffee, and refreshing campus drinks'
WHERE NOT EXISTS (SELECT 1 FROM food_categories WHERE category_name = 'Beverages');

INSERT INTO food_categories (category_name, description)
SELECT 'Fast Food', 'Burgers, noodles, and grilled sandwiches'
WHERE NOT EXISTS (SELECT 1 FROM food_categories WHERE category_name = 'Fast Food');

-- Seed Sample Food Items (15 items, idempotent)
INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Masala Dosa', 'Crispy golden dosa stuffed with spiced potato masala, served with coconut chutney and sambar.', category_id, 55.00, 'assets/images/masala-dosa.svg', 'AVAILABLE', TRUE
FROM food_categories WHERE category_name = 'Breakfast'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Masala Dosa');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Idli Sambar (3 pcs)', 'Steamed fluffy rice cakes served with hot vegetable sambar and fresh chutney.', category_id, 40.00, 'assets/images/idli-sambar.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Breakfast'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Idli Sambar (3 pcs)');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Kanda Poha', 'Light flattened rice tempered with mustard seeds, onions, peanuts, and fresh coriander.', category_id, 30.00, 'assets/images/poha.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Breakfast'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Kanda Poha');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Special Veg Thali', '2 rotis, steamed rice, dal tadka, seasonal veg curry, curd, and pickle.', category_id, 95.00, 'assets/images/veg-thali.svg', 'AVAILABLE', TRUE
FROM food_categories WHERE category_name = 'Lunch'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Special Veg Thali');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Rajma Chawal Bowl', 'Slow-cooked North Indian red kidney bean curry over fragrant basmati rice.', category_id, 75.00, 'assets/images/rajma-chawal.svg', 'AVAILABLE', TRUE
FROM food_categories WHERE category_name = 'Lunch'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Rajma Chawal Bowl');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Paneer Pulao', 'Aromatic basmati rice tossed with soft paneer cubes, green peas, and mild spices.', category_id, 85.00, 'assets/images/paneer-pulao.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Lunch'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Paneer Pulao');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Punjabi Samosa (2 pcs)', 'Crisp pastry triangles filled with spiced potatoes and peas, served with tamarind chutney.', category_id, 25.00, 'assets/images/samosa.svg', 'AVAILABLE', TRUE
FROM food_categories WHERE category_name = 'Snacks'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Punjabi Samosa (2 pcs)');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Mumbai Vada Pav', 'Hot potato vada tucked in a soft pav bun with garlic and green chilli chutneys.', category_id, 25.00, 'assets/images/vada-pav.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Snacks'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Mumbai Vada Pav');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Baked Paneer Puff', 'Flaky golden puff pastry filled with spiced paneer and capsicum.', category_id, 35.00, 'assets/images/paneer-puff.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Snacks'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Baked Paneer Puff');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Ginger Masala Chai', 'Freshly brewed Assam tea infused with crushed ginger and cardamom.', category_id, 15.00, 'assets/images/masala-chai.svg', 'AVAILABLE', TRUE
FROM food_categories WHERE category_name = 'Beverages'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Ginger Masala Chai');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Classic Cold Coffee', 'Chilled creamy coffee blended with milk and cocoa.', category_id, 50.00, 'assets/images/cold-coffee.svg', 'AVAILABLE', TRUE
FROM food_categories WHERE category_name = 'Beverages'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Classic Cold Coffee');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Mango Lassi', 'Thick chilled yogurt drink blended with sweet Alphonso mango pulp.', category_id, 45.00, 'assets/images/mango-lassi.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Beverages'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Mango Lassi');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Crispy Veg Burger', 'Herb-crusted vegetable patty with lettuce, tomato, and house mayo in a toasted bun.', category_id, 65.00, 'assets/images/veg-burger.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Fast Food'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Crispy Veg Burger');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Veg Hakka Noodles', 'Wok-tossed noodles with julienned vegetables, soy, and spring onions.', category_id, 70.00, 'assets/images/hakka-noodles.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Fast Food'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Veg Hakka Noodles');

INSERT INTO food_items (item_name, description, category_id, price, image_path, availability_status, is_popular)
SELECT 'Cheese Grilled Sandwich', 'Three-layer toasted bread loaded with veggies, green chutney, and melted cheese.', category_id, 60.00, 'assets/images/grilled-sandwich.svg', 'AVAILABLE', FALSE
FROM food_categories WHERE category_name = 'Fast Food'
AND NOT EXISTS (SELECT 1 FROM food_items WHERE item_name = 'Cheese Grilled Sandwich');

-- Default Authorized Staff Account (staff@canteenease.edu / Staff@123)
INSERT INTO users (full_name, email, password_hash, role, account_status)
SELECT 'Canteen Manager', 'staff@canteenease.edu', '$2a$10$8Q4zhwVqr0/h5z0mTc/iuOMGMw.VWv5i/sIZILOUH9Dv5tQeC8VyS', 'STAFF', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email = 'staff@canteenease.edu');
