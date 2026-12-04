package ken.vivid.application.service.notification;

import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.entities.notification.Notification;
import ken.vivid.domain.entities.article.AppliedService;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.Payment;
import ken.vivid.domain.entities.payment.PaymentStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

public class NotificationComposer {

    private static final ZoneId SHOP_ZONE = ZoneId.of("Africa/Douala");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(SHOP_ZONE);
    private static final String CURRENCY = "FCFA";
    private static final String NONE = "-";

    public NotificationMessage accountCreated(User user) {
        String body = """
                Bonjour %s,

                Bienvenue chez Vividela ! Votre compte a bien été créé.

                Vos informations :
                %s
                """.formatted(user.getFirstName(), clientDetails(user));
        return new NotificationMessage("Bienvenue chez Vividela", body);
    }

    public NotificationMessage orderCreated(User client, Order order, List<Article> articles, List<Payment> payments) {
        String body = """
                Bonjour %s,

                Votre commande n°%d a bien été enregistrée.

                Client :
                %s

                Commande :
                %s
                """.formatted(client.getFirstName(), order.getId(), clientDetails(client),
                orderDetails(order, articles, payments));
        return new NotificationMessage("Commande n°" + order.getId() + " enregistrée", body);
    }

    public NotificationMessage orderStatusChanged(User client, Order order, MovementType.OrderStatus previousStatus,
                                                  List<Article> articles, List<Payment> payments) {
        String body = """
                Bonjour %s,

                Le statut de votre commande n°%d est passé de %s à %s.

                Client :
                %s

                Commande :
                %s
                """.formatted(client.getFirstName(), order.getId(), previousStatus, order.getStatus(),
                clientDetails(client), orderDetails(order, articles, payments));
        return new NotificationMessage(
                "Commande n°" + order.getId() + " : " + order.getStatus(), body);
    }

    public NotificationMessage paymentEvent(String headline, User client, Order order, List<Article> articles,
                                            Payment payment, List<Payment> payments) {
        String body = """
                Bonjour %s,

                %s (commande n°%d).

                Paiement :
                %s

                Client :
                %s

                Commande :
                %s
                """.formatted(client.getFirstName(), headline, order.getId(), paymentDetails(payment),
                clientDetails(client), orderDetails(order, articles, payments));
        return new NotificationMessage(headline + " - commande n°" + order.getId(), body);
    }

    public NotificationMessage smsOrderEvent(String event, User client, Order order, List<Article> articles,
                                             List<Payment> payments) {
        String text = "Vividela - %s. %s".formatted(event, smsSummary(client, order, articles, payments));
        return new NotificationMessage(event + " - commande n°" + order.getId(), text);
    }

    public NotificationMessage smsPaymentEvent(String headline, User client, Order order, List<Article> articles,
                                               Payment payment, List<Payment> payments) {
        String text = "Vividela - %s. Paiement #%d de %s (%s, réf. %s). %s".formatted(headline, payment.getId(),
                money(payment.getAmount()), payment.getPaymentMethod(),
                valueOrDash(payment.getTransactionReference()),
                smsSummary(client, order, articles, payments));
        return new NotificationMessage(headline + " - commande n°" + order.getId(), text);
    }

    private String smsSummary(User client, Order order, List<Article> articles, List<Payment> payments) {
        BigDecimal netDue = order.getNetAmountDue();
        BigDecimal paid = completedTotal(payments);
        BigDecimal remaining = netDue.subtract(paid).max(BigDecimal.ZERO);
        return "Commande n°%d (%d article(s), déposée le %s), client %s %s, tél. %s. Net à payer %s, "
                .formatted(order.getId(), articles.size(), DATE.format(order.getOrderDate()),
                        client.getFirstName(), client.getLastName(), valueOrDash(client.getPhone()), money(netDue))
                + "déjà payé %s, reste à payer %s. Statut : %s.".formatted(money(paid), money(remaining),
                order.getStatus());
    }

    public NotificationMessage deliveryEscalated(Notification failed, User recipient) {
        String body = """
                Échec d'envoi définitif d'une notification au client %s %s (%s).

                Notification #%d | canal %s | type %s | tentatives %d
                Dernière erreur : %s
                Objet original : %s

                Coordonnées du client :
                %s
                """.formatted(recipient.getFirstName(), recipient.getLastName(), recipient.getUserName(),
                failed.getId(), failed.getChannel(), failed.getType(), failed.getRetryCount(),
                valueOrDash(failed.getErrorMessage()), failed.getSubject(), clientDetails(recipient));
        return new NotificationMessage("Échec d'envoi de notification", body);
    }

    private String clientDetails(User client) {
        return lines(
                "Nom complet : " + client.getFirstName() + " " + client.getLastName(),
                "Nom d'utilisateur : " + client.getUserName(),
                "Email : " + client.getEmail(),
                "Téléphone : " + client.getPhone());
    }

    private String orderDetails(Order order, List<Article> articles, List<Payment> payments) {
        BigDecimal netDue = order.getNetAmountDue();
        BigDecimal paid = completedTotal(payments);
        BigDecimal remaining = netDue.subtract(paid).max(BigDecimal.ZERO);
        return lines(
                "Date de dépôt : " + DATE.format(order.getOrderDate()),
                "Livraison prévue : " + formatDate(order.getExpectedDeliveryDate()),
                "Date de livraison : " + formatDate(order.getDeliveredAt()),
                "Statut : " + order.getStatus(),
                "Statut du paiement : " + order.getPaymentStatus(),
                "Montant total : " + money(order.getTotalAmount()),
                "Remise : " + money(order.getDiscountAmount()),
                "Net à payer : " + money(netDue),
                "Déjà payé : " + money(paid),
                "Reste à payer : " + money(remaining),
                "Notes : " + valueOrDash(order.getNotes()),
                "Articles (" + articles.size() + ") :",
                articleLines(articles),
                "Paiements (" + payments.size() + ") :",
                paymentLines(payments));
    }

    private String articleLines(List<Article> articles) {
        if (articles.isEmpty()) {
            return "  " + NONE;
        }
        return articles.stream()
                .map(article -> "  - " + article.getClothingType() + " | taille " + article.getSize()
                        + " | tissu " + article.getFabric() + " | couleur " + valueOrDash(article.getColor())
                        + " | statut " + article.getStatus()
                        + " | services " + services(article.getServices())
                        + " | total " + money(article.getTotalPrice()))
                .collect(Collectors.joining("\n"));
    }

    private String services(List<AppliedService> services) {
        return services.stream()
                .map(applied -> applied.service() + " (" + money(applied.appliedPrice()) + ")")
                .collect(Collectors.joining(", "));
    }

    private String paymentLines(List<Payment> payments) {
        if (payments.isEmpty()) {
            return "  " + NONE;
        }
        return payments.stream()
                .map(payment -> "  - #" + payment.getId() + " | " + paymentDetails(payment))
                .collect(Collectors.joining("\n"));
    }

    private String paymentDetails(Payment payment) {
        return "montant " + money(payment.getAmount())
                + " | méthode " + payment.getPaymentMethod()
                + " | statut " + payment.getStatus()
                + " | téléphone payeur " + valueOrDash(payment.getPayerPhone())
                + " | référence " + valueOrDash(payment.getTransactionReference())
                + " | payé le " + formatInstant(payment.getPaidAt());
    }

    private BigDecimal completedTotal(List<Payment> payments) {
        return payments.stream()
                .filter(payment -> payment.getStatus() == PaymentStatus.COMPLETED)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String formatDate(LocalDate date) {
        return date == null ? NONE : DATE.format(date);
    }

    private String formatInstant(Instant instant) {
        return instant == null ? NONE : DATE_TIME.format(instant);
    }

    private String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString() + " " + CURRENCY;
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? NONE : value;
    }

    private String lines(String... lines) {
        return String.join("\n", lines);
    }
}
