package ken.vivid.adapter.output.notification;

import ken.vivid.application.port.output.notification.SendNotificationEmail;
import ken.vivid.domain.exception.notification.NotificationDeliveryException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SmtpNotificationEmailAdapter implements SendNotificationEmail {

    private final JavaMailSender mailSender;

    @Value("${notifications.mail-from}")
    private String from;

    @Override
    public void send(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException e) {
            throw new NotificationDeliveryException("Email to " + to + " could not be sent", e);
        }
    }
}
