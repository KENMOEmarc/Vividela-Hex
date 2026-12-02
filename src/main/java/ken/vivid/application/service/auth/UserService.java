package ken.vivid.application.service.auth;

import ken.vivid.application.port.input.auth.GetUsersUseCase;
import ken.vivid.application.port.input.auth.updateUser.*;
import ken.vivid.application.port.input.auth.activation.ActivateUserUseCase;
import ken.vivid.application.port.input.auth.activation.DeactivateUserUseCase;
import ken.vivid.application.port.input.auth.deleteUser.DeleteUserUseCase;
import ken.vivid.domain.exception.auth.InvalidCredentialsException;
import ken.vivid.domain.exception.auth.PasswordMismatchException;
import ken.vivid.domain.exception.auth.UserAlreadyExistsException;
import ken.vivid.application.port.output.auth.DeleteUser;
import ken.vivid.application.port.output.auth.LoadUser;
import ken.vivid.application.port.output.auth.PasswordEncoder;
import ken.vivid.application.port.output.auth.SaveUser;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.dto.Role;
import ken.vivid.domain.exception.ForbiddenOperationException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.ResourceNotFoundException;

import java.util.List;

public class UserService implements GetUsersUseCase, UpdateUserUseCase,
        DeleteUserUseCase, ChangePasswordUseCase, ActivateUserUseCase, DeactivateUserUseCase {

    private final LoadUser loadUser;


    private final SaveUser saveUser;
    private final DeleteUser deleteUser;
    private final PasswordEncoder passwordEncoder;

    public UserService(LoadUser loadUser, SaveUser saveUser, DeleteUser deleteUser, PasswordEncoder passwordEncoder) {
        this.loadUser = loadUser;
        this.saveUser = saveUser;
        this.deleteUser = deleteUser;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public User update(UpdateCommand command) {
        if (command == null) {
            throw new InvalidRequestException("User update data is required");
        }

        String email = command.email() == null ? null : command.email().trim().toLowerCase();
        String userName = command.userName() == null ? null : command.userName().trim();
        if (email == null || email.isBlank()) {
            throw new InvalidRequestException("Email is required");
        }
        if (userName == null || userName.isBlank()) {
            throw new InvalidRequestException("Username is required");
        }

        User target = loadUser.loadById(command.targetUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + command.targetUserId()));

        if (command.actingUserRole() == Role.MANAGER && target.getRole() == Role.ADMIN) {
            throw new ForbiddenOperationException("A manager cannot modify an administrator account");
        }
        if (!target.getEmail().equalsIgnoreCase(email) && loadUser.existsByEmail(email)) {
            throw new UserAlreadyExistsException("This email is already in use : " + email);
        }
        if (!target.getUserName().equals(userName) && loadUser.existsByUserName(userName)) {
            throw new UserAlreadyExistsException("This username is already taken : " + userName);
        }
        if (!command.phone().equals(target.getPhone()) && loadUser.existsByPhone(command.phone())) {
            throw new UserAlreadyExistsException("This phone number is already in use : " + command.phone());
        }

        target.setFirstName(command.firstName());
        target.setLastName(command.lastName());
        target.setUserName(userName);
        target.setEmail(email);
        target.setPhone(command.phone());

        return saveUser.save(target);
    }

    @Override
    public User patch(PatchCommand patchCommand) {
        if (patchCommand == null) {
            throw new InvalidRequestException("User patch data is required");
        }

        User target = loadUser.loadById(patchCommand.targetUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + patchCommand.targetUserId()));

        if (patchCommand.firstName() != null) {
            target.setFirstName(patchCommand.firstName());
        }
        if (patchCommand.lastName() != null) {
            target.setLastName(patchCommand.lastName());
        }
        if (patchCommand.userName() != null) {
            String userName = patchCommand.userName().trim();
            if (!userName.equals(target.getUserName()) && loadUser.existsByUserName(userName)) {
                throw new UserAlreadyExistsException("This username is already taken : " + userName);
            }
            target.setUserName(userName);
        }
        if (patchCommand.email() != null) {
            String email = patchCommand.email().trim().toLowerCase();
            if (!email.equalsIgnoreCase(target.getEmail()) && loadUser.existsByEmail(email)) {
                throw new UserAlreadyExistsException("This email is already in use : " + email);
            }
            target.setEmail(email);
        }
        if (patchCommand.phone() != null) {
            if (!patchCommand.phone().equals(target.getPhone()) && loadUser.existsByPhone(patchCommand.phone())) {
                throw new UserAlreadyExistsException("This phone number is already in use : " + patchCommand.phone());
            }
            target.setPhone(patchCommand.phone());
        }
        if (patchCommand.role() != null) {
            if (target.getRole() == Role.ADMIN && patchCommand.role() != Role.ADMIN && loadUser.countByRole(Role.ADMIN) <= 1) {
                throw new InvalidRequestException("Cannot remove the administrator role from the last administrator account");
            }
            target.setRole(patchCommand.role());
        }

        return saveUser.save(target);
    }

    @Override
    public User changePassword(ChangePasswordCommand command) {
        if (command == null) {
            throw new InvalidRequestException("Password change data is required");
        }
        if (command.currentPassword() == null || command.newPassword() == null || command.confirmPassword() == null) {
            throw new InvalidRequestException("Current password, new password and confirmation are required");
        }
        User user = loadUser.loadById(command.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + command.userId()));

        if (!passwordEncoder.matches(command.currentPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Current password is incorrect");
        }
        if (!command.newPassword().equals(command.confirmPassword())) {
            throw new PasswordMismatchException("Passwords do not match");
        }

        user.setPassword(passwordEncoder.hash(command.newPassword()));
        return saveUser.save(user);
    }

    @Override
    public void delete(Long userId) {
        User target = loadUser.loadById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + userId));

        if (target.getRole() == Role.ADMIN && loadUser.countByRole(Role.ADMIN) <= 1) {
            throw new InvalidRequestException("Cannot delete the last administrator account");
        }

        deleteUser.delete(userId);
    }

    @Override
    public User activate(Long userId) {
        User user = loadUser.loadById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + userId));
        user.setActive(true);
        return saveUser.save(user);
    }

    @Override
    public User deactivate(Long userId) {
        User user = loadUser.loadById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found : " + userId));

        if (user.getRole() == Role.ADMIN && user.getActive() && countActiveAdministrators() <= 1) {
            throw new InvalidRequestException("Cannot deactivate the last active administrator account");
        }

        user.setActive(false);
        return saveUser.save(user);
    }

    private long countActiveAdministrators() {
        return loadUser.loadAllUsers().stream()
                .filter(candidate -> candidate.getRole() == Role.ADMIN && candidate.getActive())
                .count();
    }

    @Override
    public User getUserById(Long id) {
        return loadUser.loadById(id).orElseThrow(
                () -> new ResourceNotFoundException("User not found with id: " + id));
    }

    @Override
    public User getUserByEmail(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        return loadUser.loadByEmail(normalized).orElseThrow(
                () -> new ResourceNotFoundException("User not found with email: " + normalized));
    }

    @Override
    public User getUserByUsername(String username) {
        String normalized = username == null ? "" : username.trim();
        return loadUser.loadByUserName(normalized).orElseThrow(
                () -> new ResourceNotFoundException("User not found with username: " + normalized));
    }

    @Override
    public List<User> getAllUsers() {
        return loadUser.loadAllUsers();
    }

    @Override
    public List<User> getAllCustomers() {
        return loadUser.loadAllUsers().stream()
                .filter(user -> user.getRole() == Role.CUSTOMER)
                .toList();
    }
}
