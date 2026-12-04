package ken.vivid.application.service.notification;

import ken.vivid.application.port.input.notification.GetNotificationsUseCase;
import ken.vivid.application.port.input.notification.MarkNotificationReadUseCase;
import ken.vivid.application.port.input.notification.NotifyDomainEventUseCase;
import ken.vivid.application.port.input.notification.RetryFailedNotificationsUseCase;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.auth.LoadUser;
import ken.vivid.application.port.output.notification.LoadNotification;
import ken.vivid.application.port.output.notification.SaveNotification;
import ken.vivid.application.port.output.notification.SendNotificationEmail;
import ken.vivid.application.port.output.notification.SendNotificationSms;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.dto.Role;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.notification.Notification;
import ken.vivid.domain.entities.notification.NotificationChannel;
import ken.vivid.domain.entities.notification.NotificationType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.Payment;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.domain.exception.notification.NotificationDeliveryException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public class NotificationService implements NotifyDomainEventUseCase, GetNotificationsUseCase,
        MarkNotificationReadUseCase, RetryFailedNotificationsUseCase {

    private static final Map<MovementType.OrderStatus, String> SMS_ORDER_EVENTS = Map.of(
            MovementType.OrderStatus.IN_PROGRESS, "Traitement de la commande commencé",
            MovementType.OrderStatus.READY, "Commande prête",
            MovementType.OrderStatus.DELIVERED, "Commande livrée");

    private final LoadUser loadUser;
    private final LoadOrder loadOrder;
    private final LoadArticle loadArticle;
    private final LoadPayment loadPayment;
    private final LoadNotification loadNotification;
    private final SaveNotification saveNotification;
    private final SendNotificationEmail sendNotificationEmail;
    private final SendNotificationSms sendNotificationSms;
    private final NotificationComposer composer;
    private final Clock clock;

    public NotificationService(LoadUser loadUser, LoadOrder loadOrder, LoadArticle loadArticle,
                               LoadPayment loadPayment, LoadNotification loadNotification,
                               SaveNotification saveNotification, SendNotificationEmail sendNotificationEmail,
                               SendNotificationSms sendNotificationSms,
                               NotificationComposer composer, Clock clock) {
        this.loadUser = loadUser;
        this.loadOrder = loadOrder;
        this.loadArticle = loadArticle;
        this.loadPayment = loadPayment;
        this.loadNotification = loadNotification;
        this.saveNotification = saveNotification;
        this.sendNotificationEmail = sendNotificationEmail;
        this.sendNotificationSms = sendNotificationSms;
        this.composer = composer;
        this.clock = clock;
    }

    @Override
    public void notifyAccountCreated(Long userId) {
        User user = user(userId);
        dispatch(NotificationType.ACCOUNT_CREATED, user, null, null,
                composer.accountCreated(user));
    }

    @Override
    public void notifyOrderCreated(Long orderId) {
        Order order = order(orderId);
        User client = client(order);
        List<Article> articles = articles(orderId);
        List<Payment> payments = payments(orderId);
        dispatch(NotificationType.ORDER_CREATED, client, orderId, null,
                composer.orderCreated(client, order, articles, payments));
        sendSms(NotificationType.ORDER_CREATED, client, orderId, null,
                composer.smsOrderEvent("Commande déposée", client, order, articles, payments));
    }

    @Override
    public void notifyOrderStatusChanged(Long orderId, MovementType.OrderStatus previousStatus,
                                         MovementType.OrderStatus newStatus) {
        Order order = order(orderId);
        User client = client(order);
        List<Article> articles = articles(orderId);
        List<Payment> payments = payments(orderId);
        dispatch(NotificationType.ORDER_STATUS_CHANGED, client, orderId, null,
                composer.orderStatusChanged(client, order, previousStatus, articles, payments));
        String smsEvent = SMS_ORDER_EVENTS.get(newStatus);
        if (smsEvent != null) {
            sendSms(NotificationType.ORDER_STATUS_CHANGED, client, orderId, null,
                    composer.smsOrderEvent(smsEvent, client, order, articles, payments));
        }
    }

    @Override
    public void notifyPaymentRecorded(Long paymentId) {
        notifyPayment(NotificationType.PAYMENT_RECORDED, "Paiement enregistré", paymentId);
    }

    @Override
    public void notifyPaymentCompleted(Long paymentId) {
        notifyPayment(NotificationType.PAYMENT_COMPLETED, "Paiement confirmé", paymentId);
    }

    @Override
    public void notifyPaymentFailed(Long paymentId) {
        notifyPayment(NotificationType.PAYMENT_FAILED, "Paiement échoué", paymentId);
    }

    @Override
    public List<Notification> getByRecipient(Long recipientUserId) {
        return loadNotification.loadInAppByRecipientUserId(recipientUserId);
    }

    @Override
    public Notification markAsRead(Long recipientUserId, Long notificationId) {
        Notification notification = loadNotification.loadById(notificationId)
                .filter(candidate -> recipientUserId.equals(candidate.getRecipientUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found : " + notificationId));
        notification.markRead();
        return saveNotification.save(notification);
    }

    @Override
    public void retryFailedDeliveries(int maxAttempts, int batchSize) {
        for (Notification failed : loadNotification.loadRetryCandidates(maxAttempts, batchSize)) {
            if (!failed.isRetryable()) {
                continue;
            }
            User recipient = user(failed.getRecipientUserId());
            try {
                send(failed, recipient);
                failed.markSent(clock.instant());
            } catch (NotificationDeliveryException e) {
                failed.recordRetryFailure(e.getMessage(), e.isRetryable());
            }
            saveNotification.save(failed);
        }
    }

    @Override
    public void escalateExhaustedDeliveries(int maxAttempts, int batchSize) {
        List<User> staff = staff();
        if (staff.isEmpty()) {
            return;
        }
        for (Notification exhausted : loadNotification.loadNewlyExhausted(maxAttempts, batchSize)) {
            exhausted.markEscalated();
            saveNotification.save(exhausted);
            NotificationMessage alert = composer.deliveryEscalated(exhausted, user(exhausted.getRecipientUserId()));
            for (User admin : staff) {
                dispatch(NotificationType.DELIVERY_ESCALATED, admin, exhausted.getOrderId(),
                        exhausted.getPaymentId(), alert);
            }
        }
    }

    private void notifyPayment(NotificationType type, String headline, Long paymentId) {
        Payment payment = payment(paymentId);
        Order order = order(payment.getOrderId());
        User client = client(order);
        List<Article> articles = articles(order.getId());
        List<Payment> payments = payments(order.getId());
        dispatch(type, client, order.getId(), paymentId,
                composer.paymentEvent(headline, client, order, articles, payment, payments));
        sendSms(type, client, order.getId(), paymentId,
                composer.smsPaymentEvent(headline, client, order, articles, payment, payments));
    }

    private void dispatch(NotificationType type, User recipient, Long orderId, Long paymentId,
                          NotificationMessage message) {
        Instant now = clock.instant();
        Notification inApp = Notification.create(recipient.getId(), type, NotificationChannel.IN_APP,
                orderId, paymentId, message.subject(), message.body(), now);
        inApp.markSent(now);
        saveNotification.save(inApp);

        if (type.isCritical()) {
            sendEmail(type, recipient, orderId, paymentId, message);
        }
    }

    private void sendEmail(NotificationType type, User recipient, Long orderId, Long paymentId,
                           NotificationMessage message) {
        Notification email = saveNotification.save(Notification.create(recipient.getId(), type,
                NotificationChannel.EMAIL, orderId, paymentId, message.subject(), message.body(),
                clock.instant()));
        deliver(email, recipient);
    }

    private void sendSms(NotificationType type, User recipient, Long orderId, Long paymentId,
                         NotificationMessage message) {
        Notification sms = saveNotification.save(Notification.create(recipient.getId(), type,
                NotificationChannel.SMS, orderId, paymentId, message.subject(), message.body(),
                clock.instant()));
        deliver(sms, recipient);
    }

    private void deliver(Notification notification, User recipient) {
        try {
            send(notification, recipient);
            notification.markSent(clock.instant());
        } catch (NotificationDeliveryException e) {
            notification.markFailed(e.getMessage(), e.isRetryable());
        }
        saveNotification.save(notification);
    }

    private void send(Notification notification, User recipient) {
        if (notification.getChannel() == NotificationChannel.EMAIL) {
            sendNotificationEmail.send(recipient.getEmail(), notification.getSubject(), notification.getMessage());
            return;
        }
        String phone = recipient.getPhone();
        if (phone == null || phone.isBlank()) {
            throw new NotificationDeliveryException("Client sans numéro de téléphone", null, false);
        }
        sendNotificationSms.send(phone, notification.getMessage());
    }

    private List<User> staff() {
        return loadUser.loadAllUsers().stream()
                .filter(user -> user.getRole() == Role.ADMIN || user.getRole() == Role.MANAGER)
                .toList();
    }

    private User user(Long userId) {
        return loadUser.loadById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + userId));
    }

    private User client(Order order) {
        return user(order.getClientId());
    }

    private Order order(Long orderId) {
        return loadOrder.loadOrderById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found : " + orderId));
    }

    private Payment payment(Long paymentId) {
        return loadPayment.loadById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found : " + paymentId));
    }

    private List<Article> articles(Long orderId) {
        return loadArticle.loadByOrderId(orderId);
    }

    private List<Payment> payments(Long orderId) {
        return loadPayment.loadByOrderId(orderId);
    }
}
