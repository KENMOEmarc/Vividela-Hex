package ken.vivid.application.port.input.auth.activation;

import ken.vivid.domain.entities.User;

public interface ActivateUserUseCase {
    User activate(Long userId);
}
