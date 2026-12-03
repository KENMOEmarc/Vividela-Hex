package ken.vivid.domain.exception.product;

import ken.vivid.domain.exception.DomainException;

public class ProductInUseException extends DomainException {
    public ProductInUseException(String message) {
        super(message);
    }
}
