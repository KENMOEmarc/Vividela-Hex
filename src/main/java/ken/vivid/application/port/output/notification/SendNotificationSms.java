package ken.vivid.application.port.output.notification;

public interface SendNotificationSms {
    void send(String to, String body);
}
