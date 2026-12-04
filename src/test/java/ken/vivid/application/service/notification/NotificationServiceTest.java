package ken.vivid.application.service.notification;

import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.auth.LoadUser;
import ken.vivid.application.port.output.notification.LoadNotification;
import ken.vivid.application.port.output.notification.SaveNotification;
import ken.vivid.application.port.output.notification.SendNotificationEmail;
import ken.vivid.application.port.output.notification.SendNotificationSms;
import ken.vivid.application.port.output.order.LoadOrder;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.entities.notification.Notification;
import ken.vivid.domain.entities.notification.NotificationChannel;
import ken.vivid.domain.entities.notification.NotificationStatus;
import ken.vivid.domain.entities.notification.NotificationType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.Payment;
import ken.vivid.domain.entities.payment.PaymentMethodType;
import ken.vivid.domain.entities.payment.PaymentStatus;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.domain.exception.notification.NotificationDeliveryException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static ken.vivid.support.UserTestBuilder.aUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationService (application)")
class NotificationServiceTest {

    private static final Instant NOW = Instant.parse("2025-01-01T10:00:00Z");
    private static final Long CLIENT_ID = 7L;
    private static final Long ORDER_ID = 42L;
    private static final Long PAYMENT_ID = 9L;

    @Mock
    private LoadUser loadUser;
    @Mock
    private LoadOrder loadOrder;
    @Mock
    private LoadArticle loadArticle;
    @Mock
    private LoadPayment loadPayment;
    @Mock
    private LoadNotification loadNotification;
    @Mock
    private SaveNotification saveNotification;
    @Mock
    private SendNotificationEmail sendNotificationEmail;
    @Mock
    private SendNotificationSms sendNotificationSms;

    @Captor
    private ArgumentCaptor<Notification> notificationCaptor;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(loadUser, loadOrder, loadArticle, loadPayment, loadNotification,
                saveNotification, sendNotificationEmail, sendNotificationSms, new NotificationComposer(),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    @DisplayName("Account creation stores an in-app notification and emails the new user")
    void accountCreatedSendsInAppAndEmail() {
        User user = aUser().withId(CLIENT_ID).build();
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(user));
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

        service.notifyAccountCreated(CLIENT_ID);

        verify(saveNotification, org.mockito.Mockito.times(3)).save(notificationCaptor.capture());
        assertThat(notificationCaptor.getAllValues()).extracting(Notification::getChannel)
                .containsExactly(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.EMAIL);
        verify(sendNotificationEmail).send(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A non-critical payment notification is stored in-app and by SMS, never by email")
    void paymentRecordedIsInAppAndSmsOnly() {
        stubPayment();

        service.notifyPaymentRecorded(PAYMENT_ID);

        verify(saveNotification, org.mockito.Mockito.times(3)).save(notificationCaptor.capture());
        Notification stored = notificationCaptor.getAllValues().get(0);
        assertThat(stored.getChannel()).isEqualTo(NotificationChannel.IN_APP);
        assertThat(stored.getType()).isEqualTo(NotificationType.PAYMENT_RECORDED);
        assertThat(stored.getOrderId()).isEqualTo(ORDER_ID);
        assertThat(stored.getPaymentId()).isEqualTo(PAYMENT_ID);
        assertThat(stored.getStatus()).isEqualTo(NotificationStatus.SUCCESS);
        assertThat(notificationCaptor.getAllValues().get(2).getChannel()).isEqualTo(NotificationChannel.SMS);
        verify(sendNotificationEmail, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("A critical order notification is emailed to the client with order and client details")
    void orderStatusChangedEmailsClientWithDetails() {
        User client = aUser().withId(CLIENT_ID).build();
        given(loadOrder.loadOrderById(ORDER_ID)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.READY)));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(client));
        given(loadArticle.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(loadPayment.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

        service.notifyOrderStatusChanged(ORDER_ID, MovementType.OrderStatus.IN_PROGRESS, MovementType.OrderStatus.READY);

        verify(sendNotificationEmail).send(org.mockito.ArgumentMatchers.eq(client.getEmail()),
                anyString(), org.mockito.ArgumentMatchers.contains("Nom complet : Marc KENMOE"));
    }

    @Test
    @DisplayName("A failed email is recorded as FAILED without breaking the notification flow")
    void emailFailureIsRecordedAsFailed() {
        User user = aUser().withId(CLIENT_ID).build();
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(user));
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));
        doThrow(new NotificationDeliveryException("smtp down", null))
                .when(sendNotificationEmail).send(anyString(), anyString(), anyString());

        service.notifyAccountCreated(CLIENT_ID);

        verify(saveNotification, org.mockito.Mockito.times(3)).save(notificationCaptor.capture());
        Notification email = notificationCaptor.getAllValues().get(2);
        assertThat(email.getChannel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(email.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(email.getErrorMessage()).isEqualTo("smtp down");
    }

    @Test
    @DisplayName("Order deposit sends an SMS to the client")
    void orderCreatedSendsSms() {
        User client = aUser().withId(CLIENT_ID).withPhone("677000002").build();
        given(loadOrder.loadOrderById(ORDER_ID)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(client));
        given(loadArticle.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(loadPayment.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

        service.notifyOrderCreated(ORDER_ID);

        verify(sendNotificationSms).send(org.mockito.ArgumentMatchers.eq("677000002"), anyString());
    }

    @Test
    @DisplayName("A status change to READY sends an SMS, but a change to CANCELLED does not")
    void onlySelectedStatusesSendSms() {
        User client = aUser().withId(CLIENT_ID).withPhone("677000002").build();
        given(loadOrder.loadOrderById(ORDER_ID)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.READY)));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(client));
        given(loadArticle.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(loadPayment.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

        service.notifyOrderStatusChanged(ORDER_ID, MovementType.OrderStatus.IN_PROGRESS, MovementType.OrderStatus.READY);
        service.notifyOrderStatusChanged(ORDER_ID, MovementType.OrderStatus.READY, MovementType.OrderStatus.CANCELLED);

        verify(sendNotificationSms, org.mockito.Mockito.times(1)).send(anyString(), anyString());
    }

    @Test
    @DisplayName("Account creation never sends an SMS")
    void accountCreatedSendsNoSms() {
        User user = aUser().withId(CLIENT_ID).build();
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(user));
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

        service.notifyAccountCreated(CLIENT_ID);

        verify(sendNotificationSms, never()).send(anyString(), anyString());
    }

    @Test
    @DisplayName("Notifying about a missing order fails without storing anything")
    void missingOrderStoresNothing() {
        given(loadOrder.loadOrderById(ORDER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.notifyOrderCreated(ORDER_ID))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(saveNotification, never()).save(any());
    }

    @Test
    @DisplayName("A user cannot mark another user's notification as read")
    void markAsReadRejectsOtherRecipient() {
        Notification notification = Notification.restore(5L, CLIENT_ID, NotificationType.ORDER_CREATED,
                NotificationChannel.IN_APP, ORDER_ID, null, "s", "m", NotificationStatus.SUCCESS,
                null, false, 0, false, false, NOW, NOW);
        given(loadNotification.loadById(5L)).willReturn(Optional.of(notification));

        assertThatThrownBy(() -> service.markAsRead(99L, 5L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(saveNotification, never()).save(any());
    }

    @Test
    @DisplayName("A transient email failure is retried and marked sent when the retry succeeds")
    void failedEmailIsRetriedAndSent() {
        Notification failed = Notification.restore(5L, CLIENT_ID, NotificationType.ACCOUNT_CREATED,
                NotificationChannel.EMAIL, null, null, "Bienvenue", "corps", NotificationStatus.FAILED,
                "smtp down", false, 1, true, false, NOW, null);
        given(loadNotification.loadRetryCandidates(3, 100)).willReturn(List.of(failed));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(aUser().withId(CLIENT_ID).build()));

        service.retryFailedDeliveries(3, 100);

        verify(sendNotificationEmail).send(anyString(), anyString(), anyString());
        verify(saveNotification).save(notificationCaptor.capture());
        assertThat(notificationCaptor.getValue().getStatus()).isEqualTo(NotificationStatus.SUCCESS);
        assertThat(notificationCaptor.getValue().getErrorMessage()).isNull();
    }

    @Test
    @DisplayName("A failed retry increments the attempt counter and keeps the notification retryable")
    void failedRetryIncrementsCounter() {
        Notification failed = Notification.restore(5L, CLIENT_ID, NotificationType.ACCOUNT_CREATED,
                NotificationChannel.EMAIL, null, null, "Bienvenue", "corps", NotificationStatus.FAILED,
                "smtp down", false, 1, true, false, NOW, null);
        given(loadNotification.loadRetryCandidates(3, 100)).willReturn(List.of(failed));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(aUser().withId(CLIENT_ID).build()));
        doThrow(new NotificationDeliveryException("smtp down", null))
                .when(sendNotificationEmail).send(anyString(), anyString(), anyString());

        service.retryFailedDeliveries(3, 100);

        verify(saveNotification).save(notificationCaptor.capture());
        assertThat(notificationCaptor.getValue().getRetryCount()).isEqualTo(2);
        assertThat(notificationCaptor.getValue().isRetryable()).isTrue();
    }

    @Test
    @DisplayName("A non-retryable failure is never retried")
    void nonRetryableFailureIsNotSentAgain() {
        Notification failed = Notification.restore(5L, CLIENT_ID, NotificationType.PAYMENT_RECORDED,
                NotificationChannel.SMS, ORDER_ID, PAYMENT_ID, "s", "m", NotificationStatus.FAILED,
                "SMS désactivé", false, 0, false, false, NOW, null);
        given(loadNotification.loadRetryCandidates(3, 100)).willReturn(List.of(failed));

        service.retryFailedDeliveries(3, 100);

        verify(sendNotificationSms, never()).send(anyString(), anyString());
        verify(saveNotification, never()).save(any());
    }

    @Test
    @DisplayName("Exhausted notifications escalate to every admin and manager, once")
    void exhaustedNotificationEscalatesToStaff() {
        Notification exhausted = Notification.restore(5L, CLIENT_ID, NotificationType.ORDER_CREATED,
                NotificationChannel.EMAIL, ORDER_ID, null, "Commande", "corps", NotificationStatus.FAILED,
                "smtp down", false, 3, true, false, NOW, null);
        User admin = aUser().withId(50L).withRole(ken.vivid.domain.dto.Role.ADMIN).build();
        User manager = aUser().withId(51L).withRole(ken.vivid.domain.dto.Role.MANAGER).build();
        User employee = aUser().withId(52L).withRole(ken.vivid.domain.dto.Role.EMPLOYEE).build();
        given(loadNotification.loadNewlyExhausted(3, 100)).willReturn(List.of(exhausted));
        given(loadUser.loadAllUsers()).willReturn(List.of(admin, manager, employee));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(aUser().withId(CLIENT_ID).build()));
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));

        service.escalateExhaustedDeliveries(3, 100);

        verify(saveNotification, org.mockito.Mockito.atLeastOnce()).save(notificationCaptor.capture());
        List<Notification> saved = notificationCaptor.getAllValues();
        assertThat(saved.get(0).isEscalated()).isTrue();
        assertThat(saved).filteredOn(n -> n.getType() == NotificationType.DELIVERY_ESCALATED
                        && n.getChannel() == NotificationChannel.IN_APP)
                .extracting(Notification::getRecipientUserId).containsExactlyInAnyOrder(50L, 51L);
    }

    private void stubPayment() {
        Payment payment = Payment.restore(PAYMENT_ID, ORDER_ID, PaymentMethodType.CASH, BigDecimal.TEN,
                null, null, PaymentStatus.PENDING, null, 1L, NOW, NOW);
        given(loadPayment.loadById(PAYMENT_ID)).willReturn(Optional.of(payment));
        given(loadOrder.loadOrderById(ORDER_ID)).willReturn(Optional.of(anOrder(MovementType.OrderStatus.RECEIVED)));
        given(loadUser.loadById(CLIENT_ID)).willReturn(Optional.of(aUser().withId(CLIENT_ID).withRole(ken.vivid.domain.dto.Role.CUSTOMER).build()));
        given(loadArticle.loadByOrderId(ORDER_ID)).willReturn(List.of());
        given(loadPayment.loadByOrderId(ORDER_ID)).willReturn(List.of(payment));
        given(saveNotification.save(any(Notification.class))).willAnswer(invocation -> invocation.getArgument(0));
    }

    private Order anOrder(MovementType.OrderStatus status) {
        return Order.create(ORDER_ID, CLIENT_ID, LocalDate.of(2025, 1, 1), null, null, status,
                PaymentStatus.PENDING, null, new BigDecimal("1000.00"), BigDecimal.ZERO, NOW, NOW);
    }
}
