package ken.vivid.adapter.output.notification;

import com.twilio.exception.TwilioException;
import com.twilio.http.TwilioRestClient;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import ken.vivid.application.port.output.notification.SendNotificationSms;
import ken.vivid.domain.exception.notification.NotificationDeliveryException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TwilioSmsAdapter implements SendNotificationSms {

    private static final String DEFAULT_COUNTRY_CODE = "+237";

    private final boolean enabled;
    private final String fromNumber;
    private final TwilioRestClient client;

    public TwilioSmsAdapter(@Value("${twilio.enabled}") boolean enabled,
                            @Value("${twilio.account-sid:}") String accountSid,
                            @Value("${twilio.auth-token:}") String authToken,
                            @Value("${twilio.from-number:}") String fromNumber) {
        this.enabled = enabled;
        this.fromNumber = fromNumber;
        this.client = enabled ? new TwilioRestClient.Builder(accountSid, authToken).build() : null;
    }

    @Override
    public void send(String to, String body) {
        if (!enabled) {
            throw new NotificationDeliveryException("SMS désactivé (twilio.enabled=false)", null, false);
        }
        try {
            Message.creator(new PhoneNumber(toE164(to)), new PhoneNumber(fromNumber), body).create(client);
        } catch (TwilioException e) {
            throw new NotificationDeliveryException("SMS to " + to + " could not be sent", e);
        }
    }

    // Numéros saisis au format local camerounais (ex. "677 10 00 01") : Twilio exige le format E.164.
    private static String toE164(String phone) {
        String digits = phone.replaceAll("[\\s().-]", "");
        return digits.startsWith("+") ? digits : DEFAULT_COUNTRY_CODE + digits;
    }
}
