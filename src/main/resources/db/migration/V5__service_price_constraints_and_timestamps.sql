ALTER TABLE service_prices
    MODIFY clothing_type VARCHAR(50) NOT NULL,
    MODIFY service VARCHAR(50) NOT NULL,
    ADD COLUMN created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ADD CONSTRAINT uq_service_price_clothing_service UNIQUE (clothing_type, service),
    ADD CONSTRAINT chk_service_price_positive CHECK (price > 0);