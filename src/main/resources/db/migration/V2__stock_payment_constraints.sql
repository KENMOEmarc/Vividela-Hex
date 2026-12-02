-- Normalize legacy null values before enforcing domain invariants.
UPDATE stocks SET unit_price = 0 WHERE unit_price IS NULL;
UPDATE stocks SET created_at = COALESCE(created_at, updated_at, CURRENT_TIMESTAMP(6));
UPDATE stocks SET updated_at = COALESCE(updated_at, created_at, CURRENT_TIMESTAMP(6));

UPDATE product_registrations SET notes = 'Stock entry' WHERE notes IS NULL OR TRIM(notes) = '';
UPDATE product_registrations SET registered_at = COALESCE(registered_at, CURRENT_TIMESTAMP(6));

UPDATE stock_movements SET notes = 'Stock movement' WHERE notes IS NULL OR TRIM(notes) = '';
UPDATE stock_movements SET movement_date = COALESCE(movement_date, CURRENT_TIMESTAMP(6));

UPDATE payments SET payment_method_type = 'CASH' WHERE payment_method_type IS NULL;
UPDATE payments SET amount = 0 WHERE amount IS NULL;
UPDATE payments SET status = 'PENDING' WHERE status IS NULL;
UPDATE payments SET created_at = COALESCE(created_at, paid_at, CURRENT_TIMESTAMP(6));
UPDATE payments SET updated_at = COALESCE(updated_at, created_at, paid_at, CURRENT_TIMESTAMP(6));

UPDATE payments
SET transaction_reference = NULL
WHERE transaction_reference IS NOT NULL
  AND id NOT IN (
      SELECT keep_id FROM (
          SELECT MIN(id) AS keep_id
          FROM payments
          WHERE transaction_reference IS NOT NULL
          GROUP BY transaction_reference
      ) AS kept
  );

-- Make stock fields and timestamps match the domain invariants.
ALTER TABLE stocks
    MODIFY unit_price DECIMAL(12, 2) NOT NULL DEFAULT 0,
    MODIFY created_at TIMESTAMP(6) NOT NULL,
    MODIFY updated_at TIMESTAMP(6) NOT NULL;

ALTER TABLE product_registrations
    MODIFY notes VARCHAR(255) NOT NULL,
    MODIFY registered_at TIMESTAMP(6) NOT NULL;

ALTER TABLE stock_movements
    MODIFY notes VARCHAR(255) NOT NULL,
    MODIFY movement_date TIMESTAMP(6) NOT NULL;

-- Prevent duplicate transaction references.
ALTER TABLE payments
    MODIFY payment_method_type VARCHAR(255) NOT NULL,
    MODIFY amount DECIMAL(10, 2) NOT NULL,
    MODIFY status VARCHAR(255) NOT NULL,
    MODIFY created_at TIMESTAMP(6) NOT NULL,
    MODIFY updated_at TIMESTAMP(6) NOT NULL,
    ADD UNIQUE KEY uk_payments_transaction_reference (transaction_reference);
