package ken.vivid.application.port.input.auth.updateUser;

import ken.vivid.domain.dto.Role;

public record PatchCommand(Long targetUserId,
                               Role role,
                               String firstName,
                               String lastName,
                               String userName,
                               String email,
                               String phone) {
}
