package ken.vivid.adapter.output.pdf;

import ken.vivid.domain.dto.MovementType;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.payment.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenPdfOrderTicketRendererTest {

    @Test
    void rendersAPdfDocumentForAnOrder() {
        Instant now = Instant.parse("2025-01-01T10:00:00Z");
        Order order = Order.create(5L, 7L, LocalDate.of(2025, 1, 1), null, null,
                MovementType.OrderStatus.IN_PROGRESS, PaymentStatus.PENDING, null,
                new BigDecimal("80.00"), new BigDecimal("5.00"), now, now);

        byte[] pdf = new OpenPdfOrderTicketRenderer().render(order, List.of(), new BigDecimal("20.00"));

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}
