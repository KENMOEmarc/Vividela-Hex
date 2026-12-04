-- =============================================================================
-- V9 — Notifications + données métier de démonstration.
--
-- 1. Table notifications (in-app et e-mail / SMS).
-- 2. Données métier : commandes, articles, services, paiements et tickets,
--    rattachés aux clients (CUSTOMER) déjà présents dans users.
--    La table users n'est jamais modifiée. Sans client, aucune donnée n'est
--    insérée (les SELECT ne renvoient rien) et la migration reste valide.
-- Les tarifs viennent de V6 (service_prices) et ne sont pas réinsérés.
-- =============================================================================

CREATE TABLE notifications
(
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient_user_id BIGINT       NOT NULL,
    type              VARCHAR(50)  NOT NULL,
    channel           VARCHAR(20)  NOT NULL,
    order_id          BIGINT       NULL,
    payment_id        BIGINT       NULL,
    subject           VARCHAR(255) NOT NULL,
    message           TEXT         NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    error_message     VARCHAR(500) NULL,
    is_read           BIT(1)       NOT NULL DEFAULT 0,
    created_at        TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    sent_at           TIMESTAMP(6) NULL,
    CONSTRAINT fk_notifications_recipient FOREIGN KEY (recipient_user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_payment FOREIGN KEY (payment_id) REFERENCES payments (id) ON DELETE CASCADE
);

CREATE INDEX idx_notifications_recipient_created ON notifications (recipient_user_id, created_at);

-- ---------------------------------------------------------------------------
-- Clients de référence (ordre d'id, lecture seule sur users)
-- ---------------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_clients (
    seq     INT    PRIMARY KEY,
    user_id BIGINT NOT NULL
);

INSERT INTO seed_clients (seq, user_id)
SELECT ROW_NUMBER() OVER (ORDER BY id) - 1, id
FROM users
WHERE role = 'CUSTOMER';

-- ---------------------------------------------------------------------------
-- Commandes : une par client et par scénario (max 6 commandes)
-- scénario 0 : livrée et payée      1 : livrée avec remise, payée Mobile Money
-- scénario 2 : prête, non payée     3 : en cours de traitement, acompte
-- scénario 4 : en cours, non payée  5 : annulée et remboursée
-- ---------------------------------------------------------------------------
INSERT INTO orders (client_user_id, deposit_date, expected_delivery_date, delivered_at, status,
                    payment_status, notes, total_amount, discount_amount, created_at, updated_at)
SELECT c.user_id,
       DATE_SUB(CURDATE(), INTERVAL (30 - c.seq * 5) DAY),
       DATE_SUB(CURDATE(), INTERVAL (25 - c.seq * 5) DAY),
       CASE WHEN c.seq % 6 IN (0, 1) THEN DATE_SUB(CURDATE(), INTERVAL (25 - c.seq * 5) DAY) END,
       CASE c.seq % 6 WHEN 0 THEN 'DELIVERED' WHEN 1 THEN 'DELIVERED' WHEN 2 THEN 'READY'
                      WHEN 3 THEN 'IN_PROGRESS' WHEN 4 THEN 'IN_PROGRESS' ELSE 'CANCELLED' END,
       CASE c.seq % 6 WHEN 0 THEN 'COMPLETED' WHEN 1 THEN 'COMPLETED' WHEN 5 THEN 'REFUNDED' ELSE 'PENDING' END,
       CONCAT('Commande de démonstration (client ', c.seq + 1, ')'),
       0,
       CASE c.seq % 6 WHEN 1 THEN 500 ELSE 0 END,
       NOW(6), NOW(6)
FROM seed_clients c
WHERE c.seq < 6;

-- ---------------------------------------------------------------------------
-- Articles : deux par commande de démonstration
-- ---------------------------------------------------------------------------
INSERT INTO articles (order_id, clothing_type, size, fabric, color, distinction, status)
SELECT o.id, a.clothing_type, a.size, a.fabric, a.color, a.distinction,
       CASE o.status WHEN 'DELIVERED' THEN 'COMPLETED' WHEN 'READY' THEN 'PACKED'
                     WHEN 'IN_PROGRESS' THEN 'WASHING' ELSE 'PENDING' END
FROM orders o
JOIN seed_clients c ON c.user_id = o.client_user_id
     AND o.notes LIKE CONCAT('Commande de démonstration (client ', c.seq + 1, ')')
JOIN (
    SELECT 'SHIRT' AS clothing_type, 'M' AS size, 'COTTON' AS fabric, 'Blanc' AS color, NULL AS distinction
    UNION ALL SELECT 'PANTS', 'L', 'BLENDED', 'Noir', 'Tache de café'
) a
WHERE o.notes LIKE 'Commande de démonstration%';

-- Services appliqués : grille de V6 au tarif courant
INSERT INTO article_services (article_id, service, applied_price, position)
SELECT ar.id, s.service, sp.price, s.position
FROM articles ar
JOIN service_prices sp ON sp.clothing_type = ar.clothing_type AND sp.active = TRUE
JOIN (
    SELECT 'WASH' AS service, 1 AS position
    UNION ALL SELECT 'IRON', 2
) s ON s.service = sp.service
WHERE ar.clothing_type IN ('SHIRT', 'PANTS')
  AND ar.order_id IN (SELECT id FROM orders WHERE notes LIKE 'Commande de démonstration%');

-- Total = somme des services appliqués − remise
UPDATE orders o
SET o.total_amount = (
        SELECT COALESCE(SUM(s.applied_price), 0)
        FROM article_services s
        JOIN articles a ON a.id = s.article_id
        WHERE a.order_id = o.id) - o.discount_amount
WHERE o.notes LIKE 'Commande de démonstration%';

-- ---------------------------------------------------------------------------
-- Paiements : une transaction par commande payée ou remboursée
-- ---------------------------------------------------------------------------
INSERT INTO payments (order_id, payment_method_type, amount, payer_phone, transaction_reference, status,
                      paid_at, created_by, created_at, updated_at)
SELECT o.id,
       CASE WHEN o.id % 2 = 0 THEN 'CASH' ELSE 'MOBILE_PAYMENT' END,
       o.total_amount,
       CONCAT('+237 677 100 ', LPAD(o.id, 3, '0')),
       CONCAT('TXN-DEMO-', LPAD(o.id, 4, '0')),
       CASE o.payment_status WHEN 'REFUNDED' THEN 'REFUNDED' ELSE 'COMPLETED' END,
       NOW(6), NULL, NOW(6), NOW(6)
FROM orders o
WHERE o.notes LIKE 'Commande de démonstration%'
  AND o.payment_status IN ('COMPLETED', 'REFUNDED');

-- ---------------------------------------------------------------------------
-- Tickets : un par commande de démonstration
-- ---------------------------------------------------------------------------
INSERT INTO tickets (order_id, barcode, status)
SELECT o.id, CONCAT('VIV-DEMO-', LPAD(o.id, 4, '0')), 'GENERATED'
FROM orders o
WHERE o.notes LIKE 'Commande de démonstration%';

DROP TEMPORARY TABLE seed_clients;
