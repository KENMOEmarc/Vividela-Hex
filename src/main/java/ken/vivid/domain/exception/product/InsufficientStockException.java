package ken.vivid.domain.exception.product;

import ken.vivid.domain.exception.InvalidRequestException;

public class InsufficientStockException extends InvalidRequestException {
    public InsufficientStockException(String message) {
        super(message);
    }
}
