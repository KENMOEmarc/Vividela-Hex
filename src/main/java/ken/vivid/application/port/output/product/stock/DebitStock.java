package ken.vivid.application.port.output.product.stock;

import java.math.BigDecimal;
import java.time.Instant;

public interface DebitStock {
    /**
     * Atomically removes {@code quantity} from the batch only if it still holds enough stock.
     *
     * @return {@code true} if the batch was debited, {@code false} if it had insufficient stock
     */
    boolean debit(Long batchId, BigDecimal quantity, Instant now);
}
