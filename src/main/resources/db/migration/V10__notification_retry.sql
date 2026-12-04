-- Suivi des nouvelles tentatives d'envoi et de l'escalade vers le personnel.
-- retryable = FALSE pour un échec définitif (ex. SMS désactivé, client sans téléphone).

ALTER TABLE notifications
    ADD COLUMN retry_count INT       NOT NULL DEFAULT 0,
    ADD COLUMN retryable   BIT(1)    NOT NULL DEFAULT 0,
    ADD COLUMN escalated   BIT(1)    NOT NULL DEFAULT 0;

CREATE INDEX idx_notifications_status ON notifications (status);
