package ken.vivid.domain.entities.notification;

import java.time.Instant;

public class Notification {
    private static final int MAX_ERROR_LENGTH = 500;

    private Long id;
    private Long recipientUserId;
    private NotificationType type;
    private NotificationChannel channel;
    private Long orderId;
    private Long paymentId;
    private String subject;
    private String message;
    private NotificationStatus status;
    private String errorMessage;
    private boolean read;
    private Instant createdAt;
    private Instant sentAt;

    private Notification(Long id, Long recipientUserId, NotificationType type, NotificationChannel channel,
                         Long orderId, Long paymentId, String subject, String message,
                         NotificationStatus status, String errorMessage, boolean read,
                         Instant createdAt, Instant sentAt) {
        this.id = id;
        this.recipientUserId = recipientUserId;
        this.type = type;
        this.channel = channel;
        this.orderId = orderId;
        this.paymentId = paymentId;
        this.subject = subject;
        this.message = message;
        this.status = status;
        this.errorMessage = errorMessage;
        this.read = read;
        this.createdAt = createdAt;
        this.sentAt = sentAt;
    }

    public static Notification create(Long recipientUserId, NotificationType type, NotificationChannel channel,
                                      Long orderId, Long paymentId, String subject, String message,
                                      Instant createdAt) {
        if (recipientUserId == null || type == null || channel == null
                || subject == null || message == null || createdAt == null) {
            throw new IllegalArgumentException("Required notification fields cannot be null");
        }
        return new Notification(null, recipientUserId, type, channel, orderId, paymentId, subject, message,
                NotificationStatus.PENDING, null, false, createdAt, null);
    }

    public static Notification restore(Long id, Long recipientUserId, NotificationType type,
                                       NotificationChannel channel, Long orderId, Long paymentId,
                                       String subject, String message, NotificationStatus status,
                                       String errorMessage, boolean read, Instant createdAt, Instant sentAt) {
        if (id == null) {
            throw new IllegalArgumentException("Notification ID cannot be null");
        }
        return new Notification(id, recipientUserId, type, channel, orderId, paymentId, subject, message,
                status, errorMessage, read, createdAt, sentAt);
    }

    public void markSent(Instant sentAt) {
        this.status = NotificationStatus.SUCCESS;
        this.sentAt = sentAt;
    }

    public void markFailed(String reason) {
        this.status = NotificationStatus.FAILED;
        this.errorMessage = reason == null || reason.length() <= MAX_ERROR_LENGTH
                ? reason : reason.substring(0, MAX_ERROR_LENGTH);
    }

    public void markRead() {
        this.read = true;
    }

    public Long getId() { return id; }
    public Long getRecipientUserId() { return recipientUserId; }
    public NotificationType getType() { return type; }
    public NotificationChannel getChannel() { return channel; }
    public Long getOrderId() { return orderId; }
    public Long getPaymentId() { return paymentId; }
    public String getSubject() { return subject; }
    public String getMessage() { return message; }
    public NotificationStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public boolean isRead() { return read; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
}
