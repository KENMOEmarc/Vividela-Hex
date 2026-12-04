package ken.vivid.application.port.output.notification;

public interface SendNotificationEmail {
    void send(String to, String subject, String body);
}
