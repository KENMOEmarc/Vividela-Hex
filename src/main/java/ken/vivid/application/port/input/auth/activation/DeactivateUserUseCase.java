package ken.vivid.application.port.input.auth.activation;

import ken.vivid.domain.entities.User;

public interface DeactivateUserUseCase {
    User deactivate(Long userId);
}
