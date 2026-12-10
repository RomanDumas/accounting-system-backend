-- V3: Excise stamp on receipt_items, tobacco MRC prices, and FoodService matrix metadata

ALTER TABLE receipt_items
    ADD COLUMN IF NOT EXISTS excise_stamp VARCHAR(100),
    ADD COLUMN IF NOT EXISTS item_options VARCHAR(255);

ALTER TABLE tobacco_products
    ADD COLUMN IF NOT EXISTS mrc_prices VARCHAR(255);

ALTER TABLE food_service_products
    ADD COLUMN IF NOT EXISTS menu_group VARCHAR(50),
    ADD COLUMN IF NOT EXISTS item_variant VARCHAR(100),
    ADD COLUMN IF NOT EXISTS portion_size VARCHAR(20),
    ADD COLUMN IF NOT EXISTS modifier_label VARCHAR(100);
