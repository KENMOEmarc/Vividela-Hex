UPDATE products SET created_at = COALESCE(created_at, updated_at, CURRENT_TIMESTAMP(6));
UPDATE products SET updated_at = COALESCE(updated_at, created_at, CURRENT_TIMESTAMP(6));

ALTER TABLE products
    MODIFY created_at TIMESTAMP(6) NOT NULL,
    MODIFY updated_at TIMESTAMP(6) NOT NULL;
