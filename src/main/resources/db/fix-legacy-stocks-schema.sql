-- =============================================================================
-- fix-legacy-stocks-schema.sql
--
-- Migration manuelle, rejouable, pour les bases MySQL créées avant les lots
-- de stock (plusieurs lots pour un même produit).
-- =============================================================================

-- 1) Ajouter chaque colonne en vérifiant information_schema. L'ordre des
--    opérations est important: unit_price doit exister avant entry_date.
SET @exists_col := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'unit_price'
);
SET @sql := IF(@exists_col = 0,
    'ALTER TABLE stocks ADD COLUMN unit_price DECIMAL(12,2) NOT NULL DEFAULT 0 AFTER current_quantity',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @exists_col := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'entry_date'
);
SET @sql := IF(@exists_col = 0,
    'ALTER TABLE stocks ADD COLUMN entry_date DATE NOT NULL DEFAULT (CURRENT_DATE) AFTER unit_price',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @exists_col := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'expiration_date'
);
SET @sql := IF(@exists_col = 0,
    'ALTER TABLE stocks ADD COLUMN expiration_date DATE NULL AFTER entry_date',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @exists_col := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'created_at'
);
SET @sql := IF(@exists_col = 0,
    'ALTER TABLE stocks ADD COLUMN created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) AFTER expiration_date',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @exists_col := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'updated_at'
);
SET @sql := IF(@exists_col = 0,
    'ALTER TABLE stocks ADD COLUMN updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) AFTER created_at',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2) Normaliser les anciennes lignes avant de durcir les contraintes.
UPDATE stocks
SET unit_price = 0
WHERE unit_price IS NULL;

UPDATE stocks
SET entry_date = COALESCE(entry_date, CURRENT_DATE)
WHERE entry_date IS NULL;

UPDATE stocks
SET expiration_date = entry_date
WHERE expiration_date IS NOT NULL
  AND expiration_date < entry_date;

UPDATE stocks
SET created_at = COALESCE(created_at, updated_at, CURRENT_TIMESTAMP(6));

UPDATE stocks
SET updated_at = COALESCE(updated_at, created_at, CURRENT_TIMESTAMP(6));

-- 3) Aligner les contraintes avec l'entité JPA et éviter les erreurs sur les
--    anciennes colonnes nullables.
ALTER TABLE stocks
    MODIFY COLUMN unit_price DECIMAL(12,2) NOT NULL DEFAULT 0,
    MODIFY COLUMN entry_date DATE NOT NULL,
    MODIFY COLUMN expiration_date DATE NULL,
    MODIFY COLUMN created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    MODIFY COLUMN updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6);

-- 4) Supprimer l'ancien index UNIQUE sur product_id. On refait cette opération
--    une fois pour couvrir MySQL si plusieurs index uniques existent.
SET @constraint_exists := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'product_id'
      AND NON_UNIQUE = 0
      AND INDEX_NAME <> 'PRIMARY'
);
SET @idx_name := (
    SELECT INDEX_NAME FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND COLUMN_NAME = 'product_id'
      AND NON_UNIQUE = 0
      AND INDEX_NAME <> 'PRIMARY'
    LIMIT 1
);
SET @drop_sql := IF(@constraint_exists > 0,
    CONCAT('ALTER TABLE stocks DROP INDEX `', REPLACE(@idx_name, '`', '``'), '`'),
    'SELECT 1');
PREPARE stmt FROM @drop_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Optionnel: un index non unique améliore les recherches par produit.
SET @normal_index_exists := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'stocks'
      AND INDEX_NAME = 'idx_stocks_product_id'
);
SET @index_sql := IF(@normal_index_exists = 0,
    'CREATE INDEX idx_stocks_product_id ON stocks(product_id)',
    'SELECT 1');
PREPARE stmt FROM @index_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Vérification:
-- SELECT id, product_id, current_quantity, unit_price, entry_date,
--        expiration_date, created_at, updated_at
-- FROM stocks;