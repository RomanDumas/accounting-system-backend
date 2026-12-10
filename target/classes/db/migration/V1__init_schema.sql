-- AccountingSystem initial schema (PostgreSQL)
-- Matches UML Class Diagram & JOINED inheritance hierarchy 1:1

-- ==========================================
-- 1. UserAndLoyaltyModule
-- ==========================================
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    number VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE clients (
    id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    points INTEGER NOT NULL DEFAULT 0,
    loyalty_card_barcode VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE employees (
    id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(50) NOT NULL,
    username VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    badge_barcode VARCHAR(255) NOT NULL UNIQUE
);

-- ==========================================
-- 2. ProductCatalogModule
-- ==========================================
CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    barcode VARCHAR(255) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(50) NOT NULL,
    purchase_price NUMERIC(19, 2) NOT NULL,
    selling_price NUMERIC(19, 2) NOT NULL,
    price_last_updated TIMESTAMP NOT NULL,
    stock_quantity REAL NOT NULL DEFAULT 0
);

CREATE TABLE regular_products (
    id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE
);

CREATE TABLE loose_products (
    id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    mass REAL NOT NULL
);

CREATE TABLE alco_products (
    id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    excise VARCHAR(255) NOT NULL
);

CREATE TABLE tobacco_products (
    id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    excise_duty REAL NOT NULL
);

CREATE TABLE ingredients (
    id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE,
    mass INTEGER NOT NULL
);

CREATE TABLE food_service_products (
    id BIGINT PRIMARY KEY REFERENCES products(id) ON DELETE CASCADE
);

CREATE TABLE food_service_ingredients (
    food_service_product_id BIGINT NOT NULL REFERENCES food_service_products(id) ON DELETE CASCADE,
    ingredient_id BIGINT NOT NULL REFERENCES ingredients(id),
    PRIMARY KEY (food_service_product_id, ingredient_id)
);

-- ==========================================
-- 3. POSAndFiscalModule
-- ==========================================
CREATE TABLE cash_registers (
    id BIGSERIAL PRIMARY KEY,
    day_revenue NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    current_username VARCHAR(255),
    active_receipt_id BIGINT,
    mode VARCHAR(50) NOT NULL,
    current_cash_balance NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    current_card_balance NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    terminal_state VARCHAR(50) NOT NULL
);

CREATE TABLE cashier_cash_registers (
    id BIGINT PRIMARY KEY REFERENCES cash_registers(id) ON DELETE CASCADE
);

CREATE TABLE self_service_cash_registers (
    id BIGINT PRIMARY KEY REFERENCES cash_registers(id) ON DELETE CASCADE,
    age_approved BOOLEAN NOT NULL DEFAULT FALSE,
    pending_restricted_barcode VARCHAR(255)
);

CREATE TABLE shifts (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    start_date_time TIMESTAMP NOT NULL,
    end_date_time TIMESTAMP,
    cash_register_id BIGINT REFERENCES cashier_cash_registers(id)
);

CREATE TABLE receipts (
    id BIGSERIAL PRIMARY KEY,
    total_price NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    creating_time TIMESTAMP NOT NULL,
    receipt_status VARCHAR(50) NOT NULL,
    cash_register_id BIGINT REFERENCES cash_registers(id),
    employee_id BIGINT REFERENCES employees(id),
    client_id BIGINT REFERENCES clients(id),
    payment_type VARCHAR(50),
    paid_amount NUMERIC(19, 2),
    change_amount NUMERIC(19, 2),
    discount_amount NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    fiscal_number VARCHAR(255)
);

ALTER TABLE cash_registers
    ADD CONSTRAINT fk_cash_registers_active_receipt
    FOREIGN KEY (active_receipt_id) REFERENCES receipts(id) ON DELETE SET NULL;

CREATE TABLE receipt_items (
    id BIGSERIAL PRIMARY KEY,
    receipt_id BIGINT NOT NULL REFERENCES receipts(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    quantity REAL NOT NULL,
    unit_price NUMERIC(19, 2) NOT NULL,
    subtotal NUMERIC(19, 2) NOT NULL
);

CREATE TABLE fiscal_reports (
    id BIGSERIAL PRIMARY KEY,
    print_date_time TIMESTAMP NOT NULL,
    total_sales NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    cash_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    card_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    returns_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    tax_total NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    cash_register_id BIGINT REFERENCES cash_registers(id),
    shift_id BIGINT REFERENCES shifts(id)
);

CREATE TABLE x_reports (
    id BIGINT PRIMARY KEY REFERENCES fiscal_reports(id) ON DELETE CASCADE
);

CREATE TABLE z_reports (
    id BIGINT PRIMARY KEY REFERENCES fiscal_reports(id) ON DELETE CASCADE
);

-- ==========================================
-- 4. WarehouseModule
-- ==========================================
CREATE TABLE warehouses (
    id BIGSERIAL PRIMARY KEY
);

CREATE TABLE warehouse_products (
    warehouse_id BIGINT NOT NULL REFERENCES warehouses(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    PRIMARY KEY (warehouse_id, product_id)
);

CREATE TABLE suppliers (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    address VARCHAR(255),
    edrpou VARCHAR(50),
    phone VARCHAR(100) NOT NULL
);

CREATE TABLE stock_items (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES products(id),
    quantity REAL NOT NULL
);

CREATE TABLE stock_documents (
    id BIGSERIAL PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES employees(id),
    status VARCHAR(50) NOT NULL,
    date_time TIMESTAMP NOT NULL,
    warehouse_id BIGINT REFERENCES warehouses(id)
);

CREATE TABLE write_off_documents (
    id BIGINT PRIMARY KEY REFERENCES stock_documents(id) ON DELETE CASCADE,
    reason VARCHAR(50) NOT NULL,
    total_loss_cost NUMERIC(19, 2) NOT NULL DEFAULT 0.00
);

CREATE TABLE write_off_items (
    write_off_id BIGINT NOT NULL REFERENCES write_off_documents(id) ON DELETE CASCADE,
    stock_item_id BIGINT NOT NULL REFERENCES stock_items(id),
    PRIMARY KEY (write_off_id, stock_item_id)
);

CREATE TABLE inventory_acts (
    id BIGINT PRIMARY KEY REFERENCES stock_documents(id) ON DELETE CASCADE,
    category VARCHAR(50) NOT NULL,
    shortage_loss NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    is_confirmed_by_admin BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE inventory_expected_items (
    inventory_act_id BIGINT NOT NULL REFERENCES inventory_acts(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    quantity REAL NOT NULL,
    PRIMARY KEY (inventory_act_id, product_id)
);

CREATE TABLE inventory_actual_items (
    inventory_act_id BIGINT NOT NULL REFERENCES inventory_acts(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id),
    quantity REAL NOT NULL,
    PRIMARY KEY (inventory_act_id, product_id)
);

CREATE TABLE stock_transfers (
    id BIGINT PRIMARY KEY REFERENCES stock_documents(id) ON DELETE CASCADE,
    source_store_id INTEGER NOT NULL,
    target_store_id INTEGER NOT NULL,
    transfer_status VARCHAR(50) NOT NULL,
    resolution VARCHAR(50)
);

CREATE TABLE stock_transfer_sent_items (
    transfer_id BIGINT NOT NULL REFERENCES stock_transfers(id) ON DELETE CASCADE,
    stock_item_id BIGINT NOT NULL REFERENCES stock_items(id),
    PRIMARY KEY (transfer_id, stock_item_id)
);

CREATE TABLE stock_transfer_received_items (
    transfer_id BIGINT NOT NULL REFERENCES stock_transfers(id) ON DELETE CASCADE,
    stock_item_id BIGINT NOT NULL REFERENCES stock_items(id),
    PRIMARY KEY (transfer_id, stock_item_id)
);

CREATE TABLE stock_transfer_discrepancy_items (
    transfer_id BIGINT NOT NULL REFERENCES stock_transfers(id) ON DELETE CASCADE,
    stock_item_id BIGINT NOT NULL REFERENCES stock_items(id),
    PRIMARY KEY (transfer_id, stock_item_id)
);

CREATE TABLE supply_orders (
    id BIGINT PRIMARY KEY REFERENCES stock_documents(id) ON DELETE CASCADE,
    supplier_id BIGINT NOT NULL REFERENCES suppliers(id),
    expected_delivery_date DATE NOT NULL,
    transfer_status VARCHAR(50) NOT NULL
);

CREATE TABLE supply_order_items (
    supply_order_id BIGINT NOT NULL REFERENCES supply_orders(id) ON DELETE CASCADE,
    stock_item_id BIGINT NOT NULL REFERENCES stock_items(id),
    PRIMARY KEY (supply_order_id, stock_item_id)
);

-- ==========================================
-- 5. PriceTagSubsystem
-- ==========================================
CREATE TABLE price_tags (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    barcode VARCHAR(255) NOT NULL,
    creating_date DATE NOT NULL,
    price NUMERIC(19, 2) NOT NULL,
    tag_size VARCHAR(50) NOT NULL,
    is_morning_reprint BOOLEAN NOT NULL DEFAULT FALSE
);

-- Indexes for frequent lookups
CREATE INDEX idx_products_barcode ON products(barcode);
CREATE INDEX idx_products_category ON products(category);
CREATE INDEX idx_clients_loyalty_barcode ON clients(loyalty_card_barcode);
CREATE INDEX idx_employees_badge_barcode ON employees(badge_barcode);
CREATE INDEX idx_receipts_creating_time ON receipts(creating_time);
CREATE INDEX idx_shifts_employee_id ON shifts(employee_id);
