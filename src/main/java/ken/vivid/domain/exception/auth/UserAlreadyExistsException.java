package ken.vivid.domain.exception.auth;

import ken.vivid.domain.exception.DuplicateResourceException;

public class UserAlreadyExistsException extends DuplicateResourceException {
    public UserAlreadyExistsException(String message) {
        super(message);
    }
}
