package ken.vivid.domain.entities.notification;

public enum NotificationType {
    ACCOUNT_CREATED(true),
    ORDER_CREATED(true),
    ORDER_STATUS_CHANGED(true),
    PAYMENT_RECORDED(false),
    PAYMENT_COMPLETED(true),
    PAYMENT_FAILED(true),
    DELIVERY_ESCALATED(true);

    private final boolean critical;

    NotificationType(boolean critical) {
        this.critical = critical;
    }

    public boolean isCritical() {
        return critical;
    }
}
