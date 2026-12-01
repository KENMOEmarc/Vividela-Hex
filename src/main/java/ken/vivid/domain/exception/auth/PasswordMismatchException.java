package ken.vivid.domain.exception.auth;

import ken.vivid.domain.exception.InvalidRequestException;

public class PasswordMismatchException extends InvalidRequestException {
    public PasswordMismatchException(String message) {
        super(message);
    }
}
