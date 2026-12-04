-- =============================================================================
-- RESET + RE-SEED — vide toutes les données métier, ne conserve que `users`.
--
-- Sans aucun utilisateur, les blocs qui en référencent un (@staff, @c1) ne
-- sont pas insérés : la migration reste valide sur une base vide.
-- revoked_tokens n'est pas vidée : les tokens révoqués restent invalides.
--
-- Cohérence des données :
--   stocks.current_quantity = somme des entrées (IN) − consommations (CONSUMPTION)
--   orders.total_amount     = somme des services appliqués − discount_amount
--   payments.amount         = total_amount de la commande
-- =============================================================================

SET FOREIGN_KEY_CHECKS = 0;

START TRANSACTION;

-- ---------------------------------------------------------------------------
-- 1. VIDER (ordre inverse des dépendances)
-- ---------------------------------------------------------------------------
DELETE FROM stock_movements;
DELETE FROM product_registrations;
DELETE FROM stocks;
DELETE FROM products;
DELETE FROM tickets;
DELETE FROM receipts;
DELETE FROM payments;
DELETE FROM article_services;
DELETE FROM articles;
DELETE FROM orders;
DELETE FROM service_prices;

-- ---------------------------------------------------------------------------
-- 2. RÉFÉRENCES UTILISATEURS (lecture seule : la table users n'est pas modifiée)
-- ---------------------------------------------------------------------------
SET @staff = COALESCE(
    (SELECT id FROM users WHERE role = 'EMPLOYEE' ORDER BY id LIMIT 1),
    (SELECT id FROM users WHERE role IN ('MANAGER', 'ADMIN') ORDER BY id LIMIT 1),
    (SELECT id FROM users ORDER BY id LIMIT 1));

SET @c1 = COALESCE(
    (SELECT id FROM users WHERE role = 'CUSTOMER' ORDER BY id LIMIT 0, 1),
    (SELECT id FROM users ORDER BY id LIMIT 0, 1));
SET @c2 = COALESCE(
    (SELECT id FROM users WHERE role = 'CUSTOMER' ORDER BY id LIMIT 1, 1),
    @c1);
SET @c3 = COALESCE(
    (SELECT id FROM users WHERE role = 'CUSTOMER' ORDER BY id LIMIT 2, 1),
    @c2);

-- ---------------------------------------------------------------------------
-- 3. TARIFS (grille complète du V6)
-- ---------------------------------------------------------------------------
INSERT INTO service_prices (clothing_type, service, price, active) VALUES
('SHIRT', 'WASH', 500, TRUE), ('SHIRT', 'IRON', 300, TRUE), ('SHIRT', 'DRY_CLEAN', 1500, TRUE), ('SHIRT', 'STAIN_REMOVAL', 1000, TRUE), ('SHIRT', 'DEYING', 1800, TRUE), ('SHIRT', 'ALTERATION', 1200, TRUE),
('T_SHIRT', 'WASH', 400, TRUE), ('T_SHIRT', 'IRON', 200, TRUE), ('T_SHIRT', 'DRY_CLEAN', 1200, TRUE), ('T_SHIRT', 'STAIN_REMOVAL', 900, TRUE), ('T_SHIRT', 'DEYING', 1500, TRUE), ('T_SHIRT', 'ALTERATION', 1000, TRUE),
('PANTS', 'WASH', 800, TRUE), ('PANTS', 'IRON', 500, TRUE), ('PANTS', 'DRY_CLEAN', 2000, TRUE), ('PANTS', 'STAIN_REMOVAL', 1500, TRUE), ('PANTS', 'DEYING', 2500, TRUE), ('PANTS', 'ALTERATION', 2000, TRUE),
('JEANS', 'WASH', 900, TRUE), ('JEANS', 'IRON', 500, TRUE), ('JEANS', 'DRY_CLEAN', 2200, TRUE), ('JEANS', 'STAIN_REMOVAL', 1600, TRUE), ('JEANS', 'DEYING', 2700, TRUE), ('JEANS', 'ALTERATION', 2200, TRUE),
('SKIRT', 'WASH', 900, TRUE), ('SKIRT', 'IRON', 600, TRUE), ('SKIRT', 'DRY_CLEAN', 1800, TRUE), ('SKIRT', 'STAIN_REMOVAL', 1200, TRUE), ('SKIRT', 'DEYING', 2200, TRUE), ('SKIRT', 'ALTERATION', 1800, TRUE),
('DRESS', 'WASH', 1000, TRUE), ('DRESS', 'IRON', 700, TRUE), ('DRESS', 'DRY_CLEAN', 2500, TRUE), ('DRESS', 'STAIN_REMOVAL', 1800, TRUE), ('DRESS', 'DEYING', 3000, TRUE), ('DRESS', 'ALTERATION', 2500, TRUE),
('JACKET', 'WASH', 1500, TRUE), ('JACKET', 'IRON', 700, TRUE), ('JACKET', 'DRY_CLEAN', 3000, TRUE), ('JACKET', 'STAIN_REMOVAL', 2000, TRUE), ('JACKET', 'DEYING', 3500, TRUE), ('JACKET', 'ALTERATION', 3000, TRUE),
('COAT', 'WASH', 2000, TRUE), ('COAT', 'IRON', 1000, TRUE), ('COAT', 'DRY_CLEAN', 4000, TRUE), ('COAT', 'STAIN_REMOVAL', 2500, TRUE), ('COAT', 'DEYING', 4500, TRUE), ('COAT', 'ALTERATION', 3500, TRUE),
('SWEATER', 'WASH', 800, TRUE), ('SWEATER', 'IRON', 500, TRUE), ('SWEATER', 'DRY_CLEAN', 1800, TRUE), ('SWEATER', 'STAIN_REMOVAL', 1200, TRUE), ('SWEATER', 'DEYING', 2200, TRUE), ('SWEATER', 'ALTERATION', 1800, TRUE),
('BLOUSE', 'WASH', 600, TRUE), ('BLOUSE', 'IRON', 300, TRUE), ('BLOUSE', 'DRY_CLEAN', 1500, TRUE), ('BLOUSE', 'STAIN_REMOVAL', 1000, TRUE), ('BLOUSE', 'DEYING', 1800, TRUE), ('BLOUSE', 'ALTERATION', 1200, TRUE),
('UNDERWEAR', 'WASH', 200, TRUE), ('UNDERWEAR', 'IRON', 100, TRUE), ('UNDERWEAR', 'DRY_CLEAN', 600, TRUE), ('UNDERWEAR', 'STAIN_REMOVAL', 500, TRUE), ('UNDERWEAR', 'DEYING', 800, TRUE), ('UNDERWEAR', 'ALTERATION', 700, TRUE),
('SOCKS', 'WASH', 100, TRUE), ('SOCKS', 'IRON', 50, TRUE), ('SOCKS', 'DRY_CLEAN', 400, TRUE), ('SOCKS', 'STAIN_REMOVAL', 300, TRUE), ('SOCKS', 'DEYING', 500, TRUE), ('SOCKS', 'ALTERATION', 500, TRUE),
('SUIT', 'WASH', 2500, TRUE), ('SUIT', 'IRON', 1200, TRUE), ('SUIT', 'DRY_CLEAN', 5000, TRUE), ('SUIT', 'STAIN_REMOVAL', 3000, TRUE), ('SUIT', 'DEYING', 6000, TRUE), ('SUIT', 'ALTERATION', 4000, TRUE),
('VEST', 'WASH', 600, TRUE), ('VEST', 'IRON', 300, TRUE), ('VEST', 'DRY_CLEAN', 1500, TRUE), ('VEST', 'STAIN_REMOVAL', 1000, TRUE), ('VEST', 'DEYING', 1800, TRUE), ('VEST', 'ALTERATION', 1200, TRUE),
('SHORTS', 'WASH', 500, TRUE), ('SHORTS', 'IRON', 300, TRUE), ('SHORTS', 'DRY_CLEAN', 1300, TRUE), ('SHORTS', 'STAIN_REMOVAL', 900, TRUE), ('SHORTS', 'DEYING', 1600, TRUE), ('SHORTS', 'ALTERATION', 1000, TRUE),
('SCARF', 'WASH', 400, TRUE), ('SCARF', 'IRON', 200, TRUE), ('SCARF', 'DRY_CLEAN', 1200, TRUE), ('SCARF', 'STAIN_REMOVAL', 800, TRUE), ('SCARF', 'DEYING', 1500, TRUE), ('SCARF', 'ALTERATION', 900, TRUE),
('GLOVES', 'WASH', 400, TRUE), ('GLOVES', 'IRON', 150, TRUE), ('GLOVES', 'DRY_CLEAN', 1000, TRUE), ('GLOVES', 'STAIN_REMOVAL', 800, TRUE), ('GLOVES', 'DEYING', 1400, TRUE), ('GLOVES', 'ALTERATION', 900, TRUE),
('BELT', 'WASH', 300, TRUE), ('BELT', 'IRON', 100, TRUE), ('BELT', 'DRY_CLEAN', 800, TRUE), ('BELT', 'STAIN_REMOVAL', 700, TRUE), ('BELT', 'DEYING', 1200, TRUE), ('BELT', 'ALTERATION', 1000, TRUE);

-- ---------------------------------------------------------------------------
-- 4. STOCK : produits, lots, entrées (registrations) et consommations
-- ---------------------------------------------------------------------------
INSERT INTO products (id, name, threshold_value, measurement_unit, created_at, updated_at) VALUES
(1, 'Lessive liquide',   20, 'LITER',  NOW(6), NOW(6)),
(2, 'Adoucissant',       10, 'LITER',  NOW(6), NOW(6)),
(3, 'Détachant textile', 5,  'LITER',  NOW(6), NOW(6)),
(4, 'Eau de Javel',      8,  'LITER',  NOW(6), NOW(6)),
(5, 'Amidon en poudre',  3,  'KG',     NOW(6), NOW(6)),
(6, 'Sachets de parfum', 15, 'PACKET', NOW(6), NOW(6)),
(7, 'Cintres',           50, 'UNIT',   NOW(6), NOW(6)),
(8, 'Sacs plastiques',   20, 'PACKET', NOW(6), NOW(6));

-- current_quantity = entrées − consommations
INSERT INTO stocks (id, product_id, current_quantity, unit_price, entry_date, expiration_date, created_at, updated_at) VALUES
(1, 1, 35,  1500, '2025-09-01', '2026-09-01', NOW(6), NOW(6)),  -- 60 − 25
(2, 2, 18,  1200, '2025-09-01', '2026-03-01', NOW(6), NOW(6)),  -- 30 − 12
(3, 3, 14,  2000, '2025-09-15', '2026-06-15', NOW(6), NOW(6)),  -- 20 − 6
(4, 4, 14,  900,  '2025-10-01', '2026-10-01', NOW(6), NOW(6)),  -- 24 − 10
(5, 5, 3,   3500, '2025-08-20', '2026-08-20', NOW(6), NOW(6)),  -- 8 − 5
(6, 6, 22,  150,  '2025-10-10', '2026-10-10', NOW(6), NOW(6)),  -- 40 − 18
(7, 7, 165, 250,  '2025-07-05', '2026-07-05', NOW(6), NOW(6)),  -- 200 − 35
(8, 8, 60,  60,   '2025-10-20', '2026-10-20', NOW(6), NOW(6));  -- 100 − 40

INSERT INTO product_registrations (id, product_id, employee_user_id, quantity, registration_type, notes, registered_at)
SELECT v.* FROM (VALUES
ROW(1, 1, @staff, 60,  'IN', 'Livraison fournisseur', '2025-09-01 09:00:00'),
ROW(2, 2, @staff, 30,  'IN', 'Livraison fournisseur', '2025-09-01 09:10:00'),
ROW(3, 3, @staff, 20,  'IN', 'Livraison fournisseur', '2025-09-15 10:00:00'),
ROW(4, 4, @staff, 24,  'IN', 'Livraison fournisseur', '2025-10-01 08:30:00'),
ROW(5, 5, @staff, 8,   'IN', 'Livraison fournisseur', '2025-08-20 11:00:00'),
ROW(6, 6, @staff, 40,  'IN', 'Livraison fournisseur', '2025-10-10 14:00:00'),
ROW(7, 7, @staff, 200, 'IN', 'Livraison fournisseur', '2025-07-05 09:00:00'),
ROW(8, 8, @staff, 100, 'IN', 'Livraison fournisseur', '2025-10-20 15:00:00')
) v WHERE @staff IS NOT NULL;

INSERT INTO stock_movements (id, stock_id, treatment_id, user_id, quantity, movement_type, notes, movement_date)
SELECT v.* FROM (VALUES
ROW(1, 1, NULL, @staff, 25, 'CONSUMPTION', 'Consommation lavage',       '2025-10-15 12:00:00'),
ROW(2, 2, NULL, @staff, 12, 'CONSUMPTION', 'Consommation adoucissant',  '2025-10-15 12:05:00'),
ROW(3, 3, NULL, @staff, 6,  'CONSUMPTION', 'Consommation détachage',    '2025-10-20 13:00:00'),
ROW(4, 4, NULL, @staff, 10, 'CONSUMPTION', 'Consommation désinfection', '2025-10-22 09:00:00'),
ROW(5, 5, NULL, @staff, 5,  'CONSUMPTION', 'Consommation repassage',    '2025-11-01 09:00:00'),
ROW(6, 6, NULL, @staff, 18, 'CONSUMPTION', 'Consommation parfumage',    '2025-11-02 10:00:00'),
ROW(7, 7, NULL, @staff, 35, 'CONSUMPTION', 'Consommation cintrage',     '2025-11-05 11:00:00'),
ROW(8, 8, NULL, @staff, 40, 'CONSUMPTION', 'Consommation emballage',    '2025-11-06 11:00:00')
) v WHERE @staff IS NOT NULL;

-- ---------------------------------------------------------------------------
-- 5. COMMANDES (total calculé à l'étape 6)
-- ---------------------------------------------------------------------------
INSERT INTO orders (id, client_user_id, deposit_date, expected_delivery_date, delivered_at, status, payment_status, notes, total_amount, discount_amount, created_at, updated_at)
SELECT v.* FROM (VALUES
ROW(1, @c1, '2025-11-03', '2025-11-06', '2025-11-06', 'DELIVERED',   'COMPLETED', 'Commande livrée',          0, 0,   '2025-11-03 09:00:00', '2025-11-06 17:00:00'),
ROW(2, @c2, '2025-11-04', '2025-11-10', '2025-11-09', 'DELIVERED',   'COMPLETED', 'Réduction fidélité 500 F', 0, 500, '2025-11-04 10:30:00', '2025-11-09 16:00:00'),
ROW(3, @c3, '2025-11-15', '2025-11-20', '2025-11-19', 'READY',       'PENDING',   'En attente de paiement',   0, 0,   '2025-11-15 08:45:00', '2025-11-19 12:00:00'),
ROW(4, @c1, '2025-11-25', '2025-12-02', '2025-12-02', 'IN_PROGRESS', 'PENDING',   'Costume à retoucher',      0, 0,   '2025-11-25 14:00:00', '2025-11-26 09:00:00'),
ROW(5, @c2, '2025-11-27', '2025-12-04', '2025-12-04', 'IN_PROGRESS', 'PENDING',   NULL,                       0, 0,   '2025-11-27 11:15:00', '2025-11-28 10:00:00'),
ROW(6, @c3, '2025-11-28', '2025-12-01', '2025-12-01', 'CANCELLED',   'REFUNDED',  'Annulée par le client',    0, 0,   '2025-11-28 09:30:00', '2025-11-28 15:00:00')
) v WHERE @staff IS NOT NULL;

-- ---------------------------------------------------------------------------
-- 6. ARTICLES, SERVICES APPLIQUÉS (au tarif courant) ET TOTAUX
-- ---------------------------------------------------------------------------
INSERT INTO articles (id, order_id, clothing_type, size, fabric, color, distinction, status, created_at, updated_at)
SELECT v.* FROM (VALUES
ROW(1,  1, 'SHIRT',     'M',     'COTTON',  'Blanc',           NULL,               'COMPLETED', '2025-11-03 09:10:00', '2025-11-06 17:00:00'),
ROW(2,  1, 'PANTS',     'L',     'BLENDED', 'Noir',            'Tache de café',    'COMPLETED', '2025-11-03 09:12:00', '2025-11-06 17:00:00'),
ROW(3,  2, 'JACKET',    'L',     'WOOL',    'Bleu marine',     NULL,               'COMPLETED', '2025-11-04 10:40:00', '2025-11-09 16:00:00'),
ROW(4,  2, 'DRESS',     'S',     'SILK',    'Rouge',           NULL,               'COMPLETED', '2025-11-04 10:45:00', '2025-11-09 16:00:00'),
ROW(5,  3, 'T_SHIRT',   'M',     'COTTON',  'Gris',            NULL,               'PACKED',    '2025-11-15 09:00:00', '2025-11-19 12:00:00'),
ROW(6,  3, 'JEANS',     'M',     'COTTON',  'Bleu',            'Tache de graisse', 'PACKED',    '2025-11-15 09:05:00', '2025-11-19 12:00:00'),
ROW(7,  4, 'SUIT',      'L',     'WOOL',    'Gris anthracite', 'Ourlet à reprendre','WASHING',  '2025-11-25 14:10:00', '2025-11-26 09:00:00'),
ROW(8,  4, 'SWEATER',   'M',     'WOOL',    'Beige',           NULL,               'WASHING',   '2025-11-25 14:15:00', '2025-11-26 09:00:00'),
ROW(9,  5, 'BLOUSE',    'S',     'SILK',    'Blanc',           NULL,               'IRONING',   '2025-11-27 11:20:00', '2025-11-28 10:00:00'),
ROW(10, 5, 'UNDERWEAR', 'UNIQUE','COTTON',  'Blanc',           NULL,               'PENDING',   '2025-11-27 11:25:00', '2025-11-28 10:00:00'),
ROW(11, 6, 'SHIRT',     'L',     'COTTON',  'Bleu clair',      NULL,               'PENDING',   '2025-11-28 09:35:00', '2025-11-28 15:00:00'),
ROW(12, 6, 'PANTS',     'M',     'BLENDED', 'Beige',           NULL,               'PENDING',   '2025-11-28 09:40:00', '2025-11-28 15:00:00')
) v WHERE @staff IS NOT NULL;

INSERT INTO article_services (article_id, service, applied_price, position)
SELECT a.id, s.service, sp.price, s.position
FROM (
    SELECT 1 AS article_id, 'WASH' AS service, 1 AS position
    UNION ALL SELECT 1, 'IRON', 2
    UNION ALL SELECT 2, 'WASH', 1
    UNION ALL SELECT 2, 'IRON', 2
    UNION ALL SELECT 2, 'STAIN_REMOVAL', 3
    UNION ALL SELECT 3, 'DRY_CLEAN', 1
    UNION ALL SELECT 3, 'IRON', 2
    UNION ALL SELECT 4, 'DRY_CLEAN', 1
    UNION ALL SELECT 4, 'IRON', 2
    UNION ALL SELECT 5, 'WASH', 1
    UNION ALL SELECT 5, 'IRON', 2
    UNION ALL SELECT 6, 'WASH', 1
    UNION ALL SELECT 6, 'STAIN_REMOVAL', 2
    UNION ALL SELECT 7, 'DRY_CLEAN', 1
    UNION ALL SELECT 7, 'IRON', 2
    UNION ALL SELECT 8, 'WASH', 1
    UNION ALL SELECT 9, 'DRY_CLEAN', 1
    UNION ALL SELECT 9, 'IRON', 2
    UNION ALL SELECT 10, 'WASH', 1
    UNION ALL SELECT 11, 'WASH', 1
    UNION ALL SELECT 11, 'IRON', 2
    UNION ALL SELECT 12, 'DRY_CLEAN', 1
) AS s
JOIN articles a ON a.id = s.article_id
JOIN service_prices sp ON sp.clothing_type = a.clothing_type AND sp.service = s.service;

UPDATE orders o
SET o.total_amount = (
        SELECT COALESCE(SUM(s.applied_price), 0)
        FROM article_services s
        JOIN articles a ON a.id = s.article_id
        WHERE a.order_id = o.id) - o.discount_amount;

-- ---------------------------------------------------------------------------
-- 7. PAIEMENTS, REÇUS, TICKETS
-- ---------------------------------------------------------------------------
INSERT INTO payments (id, order_id, payment_method_type, amount, payer_phone, transaction_reference, status, paid_at, created_by, created_at, updated_at)
SELECT v.* FROM (VALUES
ROW(1, 1, 'CASH',           (SELECT total_amount FROM orders WHERE id = 1), '+237 677 100 001', 'TXN-2025-0001', 'COMPLETED', '2025-11-06 17:00:00', @staff, '2025-11-06 17:00:00', '2025-11-06 17:00:00'),
ROW(2, 2, 'MOBILE_PAYMENT', (SELECT total_amount FROM orders WHERE id = 2), '+237 677 100 002', 'TXN-2025-0002', 'COMPLETED', '2025-11-09 16:00:00', @staff, '2025-11-09 16:00:00', '2025-11-09 16:00:00'),
ROW(3, 6, 'MOBILE_PAYMENT', (SELECT total_amount FROM orders WHERE id = 6), '+237 677 100 003', 'TXN-2025-0003', 'REFUNDED',  '2025-11-28 15:00:00', @staff, '2025-11-28 09:30:00', '2025-11-28 15:00:00')
) v WHERE @staff IS NOT NULL;

INSERT INTO receipts (order_id, receipt_url, created_at)
SELECT v.* FROM (VALUES
ROW(1, '/receipts/order-1.pdf', '2025-11-06 17:00:00'),
ROW(2, '/receipts/order-2.pdf', '2025-11-09 16:00:00')
) v WHERE @staff IS NOT NULL;

INSERT INTO tickets (order_id, barcode, status)
SELECT v.* FROM (VALUES
ROW(1, 'VIV-2025-0001', 'GENERATED'),
ROW(2, 'VIV-2025-0002', 'GENERATED'),
ROW(3, 'VIV-2025-0003', 'GENERATED'),
ROW(4, 'VIV-2025-0004', 'GENERATED'),
ROW(5, 'VIV-2025-0005', 'GENERATED'),
ROW(6, 'VIV-2025-0006', 'GENERATED')
) v WHERE @staff IS NOT NULL;

COMMIT;

SET FOREIGN_KEY_CHECKS = 1;
