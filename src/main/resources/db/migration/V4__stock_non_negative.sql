ALTER TABLE stocks
    ADD CONSTRAINT chk_stocks_current_quantity_non_negative CHECK (current_quantity >= 0);
