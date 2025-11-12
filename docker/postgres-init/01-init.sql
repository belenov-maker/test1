-- Initialize test database with sample data
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Create sample tables
CREATE TABLE users (
    id SERIAL PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    created_at TIMESTAMP DEFAULT NOW(),
    updated_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE products (
    id SERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    price DECIMAL(10,2) NOT NULL,
    category_id INTEGER,
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE orders (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES users(id),
    total_amount DECIMAL(10,2) NOT NULL,
    status VARCHAR(20) DEFAULT 'pending',
    created_at TIMESTAMP DEFAULT NOW()
);

CREATE TABLE order_items (
    id SERIAL PRIMARY KEY,
    order_id INTEGER REFERENCES orders(id),
    product_id INTEGER REFERENCES products(id),
    quantity INTEGER NOT NULL,
    price DECIMAL(10,2) NOT NULL
);

-- Insert sample data
INSERT INTO users (username, email) VALUES
    ('john_doe', 'john@example.com'),
    ('jane_smith', 'jane@example.com'),
    ('bob_wilson', 'bob@example.com'),
    ('alice_brown', 'alice@example.com'),
    ('charlie_davis', 'charlie@example.com');

INSERT INTO products (name, description, price, category_id) VALUES
    ('Laptop', 'High-performance laptop', 999.99, 1),
    ('Mouse', 'Wireless optical mouse', 29.99, 1),
    ('Keyboard', 'Mechanical keyboard', 79.99, 1),
    ('Monitor', '24-inch LED monitor', 199.99, 1),
    ('Headphones', 'Noise-canceling headphones', 149.99, 2);

INSERT INTO orders (user_id, total_amount, status) VALUES
    (1, 1299.97, 'completed'),
    (2, 229.98, 'pending'),
    (3, 79.99, 'completed'),
    (4, 349.98, 'shipped'),
    (5, 149.99, 'pending');

INSERT INTO order_items (order_id, product_id, quantity, price) VALUES
    (1, 1, 1, 999.99),
    (1, 2, 1, 29.99),
    (1, 3, 1, 79.99),
    (2, 4, 1, 199.99),
    (2, 2, 1, 29.99),
    (3, 3, 1, 79.99),
    (4, 4, 1, 199.99),
    (4, 5, 1, 149.99),
    (5, 5, 1, 149.99);

-- Create indexes for better performance
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_products_category ON products(category_id);
CREATE INDEX idx_orders_user_id ON orders(user_id);
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_order_items_order_id ON order_items(order_id);
CREATE INDEX idx_order_items_product_id ON order_items(product_id);