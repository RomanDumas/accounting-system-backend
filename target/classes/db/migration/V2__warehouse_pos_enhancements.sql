-- V2: UnitOfMeasure on products, supplier-product assortment, stores directory, and cash operations / encashment log

-- 1. Unit of Measure on products (PCS='шт', KG='кг', G='г')
ALTER TABLE products
    ADD COLUMN unit_of_measure VARCHAR(20) NOT NULL DEFAULT 'PCS';

UPDATE products SET unit_of_measure = 'KG' WHERE id IN (SELECT id FROM loose_products);
UPDATE products SET unit_of_measure = 'G' WHERE id IN (SELECT id FROM ingredients);

-- 2. Supplier assortment binding
CREATE TABLE supplier_products (
    supplier_id BIGINT NOT NULL REFERENCES suppliers(id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    PRIMARY KEY (supplier_id, product_id)
);

-- 3. Stores directory for inter-store StockTransfer validation
CREATE TABLE stores (
    id INTEGER PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    address VARCHAR(255) NOT NULL
);

-- 4. Cash drawer operations (CASH_IN, CASH_OUT, ENCASHMENT)
CREATE TABLE cash_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_type VARCHAR(30) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    expected_amount NUMERIC(19, 2),
    discrepancy NUMERIC(19, 2),
    comment VARCHAR(255),
    created_at TIMESTAMP NOT NULL,
    employee_id BIGINT NOT NULL REFERENCES employees(id),
    shift_id BIGINT REFERENCES shifts(id),
    cash_register_id BIGINT NOT NULL REFERENCES cash_registers(id)
);

CREATE INDEX idx_cash_operations_created_at ON cash_operations(created_at DESC);
