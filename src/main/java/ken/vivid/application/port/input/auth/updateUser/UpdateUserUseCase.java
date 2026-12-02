package ken.vivid.application.port.input.auth.updateUser;

import ken.vivid.domain.entities.User;

public interface UpdateUserUseCase {
    User update(UpdateCommand updateCommand);

    User patch(PatchCommand patchCommand);
}
