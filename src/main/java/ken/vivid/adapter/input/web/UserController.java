package ken.vivid.adapter.input.web;

import jakarta.validation.Valid;
import ken.vivid.adapter.input.web.dto.UserDto;
import ken.vivid.adapter.input.web.payloads.ApiResponse;
import ken.vivid.adapter.input.web.payloads.auth.ChangePasswordRequest;
import ken.vivid.adapter.input.web.payloads.auth.PatchUserRequest;
import ken.vivid.adapter.input.web.payloads.auth.RegisterRequest;
import ken.vivid.adapter.input.web.payloads.auth.UpdateUserRequest;
import ken.vivid.application.port.input.auth.GetUsersUseCase;
import ken.vivid.application.port.input.auth.saveUser.RegisterUseCase;
import ken.vivid.application.port.input.auth.saveUser.StoreCommand;
import ken.vivid.application.port.input.auth.updateUser.*;
import ken.vivid.application.port.input.auth.deleteUser.DeleteUserUseCase;
import ken.vivid.application.port.input.auth.GetCurrentUserUseCase;
import ken.vivid.application.port.input.auth.activation.ActivateUserUseCase;
import ken.vivid.application.port.input.auth.activation.DeactivateUserUseCase;
import ken.vivid.domain.dto.Role;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.exception.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final GetCurrentUserUseCase getCurrentUserUseCase;
    private final GetUsersUseCase getUsersUseCase;
    private final RegisterUseCase registerUseCase;
    private final UpdateUserUseCase updateUserUseCase;
    private final DeleteUserUseCase deleteUserUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;
    private final ActivateUserUseCase activateUserUseCase;
    private final DeactivateUserUseCase deactivateUserUseCase;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserDto>> getCurrentUser(Authentication authentication) {
        log.debug("Fetching authenticated user profile for principal={}", authentication.getName());
        var user = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("User profile", UserDto.from(user)));
    }

    // Get all users
    @GetMapping
    public ResponseEntity<ApiResponse<List<UserDto>>> getAllUsers(Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        log.info("Fetching all users requested by principal={}", actingUser.getUserName());
        List<User> users = getUsersUseCase.getAllUsers();
        List<UserDto> userDtos = users.stream().map(UserDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("All users", userDtos));
    }

    @GetMapping("/customers")
    public ResponseEntity<ApiResponse<List<UserDto>>> getAllCustomers(Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        log.info("Fetching all customers requested by principal={}", actingUser.getUserName());
        List<User> customers = getUsersUseCase.getAllCustomers();
        List<UserDto> customerDtos = customers.stream().map(UserDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("All customers", customerDtos));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<UserDto>> store(@Valid @RequestBody RegisterRequest request,
                                                      Authentication authentication) {
        log.info("Admin/manager account creation requested for email={} by principal={}", request.getEmail(), authentication.getName());
        User user = registerUseCase.store(new StoreCommand(
                null,
                request.getFirstName(),
                request.getLastName(),
                request.getUserName(),
                request.getEmail(),
                request.getPhone(),
                request.getPassword(),
                request.getConfirmPassword(),
                parseRole(request.getRole())
        ));
        log.info("Managed account created for email={} by principal={}", user.getEmail(), authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Account created successfully", UserDto.from(user)));
    }


    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ApiResponse<UserDto>> update(@PathVariable Long id,
                                                       @Valid @RequestBody UpdateUserRequest request,
                                                       Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        log.info("Profile update requested for userId={} by principal={}", id, actingUser.getUserName());
        User updated = updateUserUseCase.update(new UpdateCommand(
                id,
                actingUser.getRole(),
                request.getFirstName(),
                request.getLastName(),
                request.getUserName(),
                request.getEmail(),
                request.getPhone()
        ));
        log.info("Profile updated successfully for userId={}", updated.getId());
        return ResponseEntity.ok(ApiResponse.success("Profile updated", UserDto.from(updated)));
    }

    //Write a patch endpoint to update the user's role and password, only accessible by admins
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDto>> patch(@PathVariable Long id,
                                                     @Valid @RequestBody PatchUserRequest request,
                                                      Authentication authentication) {
        log.info("Admin account update requested for userId={} by principal={}", id, authentication.getName());
        User updated = updateUserUseCase.patch(new PatchCommand(
                id,
                request.getRole(),
                request.getFirstName(),
                request.getLastName(),
                request.getUserName(),
                request.getEmail(),
                request.getPhone()
        ));
        return ResponseEntity.ok(ApiResponse.success("User updated", UserDto.from(updated)));
    }

    /** Deliberately self-service only — no admin override to change someone else's password. */
    @PutMapping("/{id}/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@PathVariable Long id,
                                                            @Valid @RequestBody ChangePasswordRequest request,
                                                            Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        log.info("Password update requested for userId={} by principal={}", id, actingUser.getUserName());
        if (!actingUser.getId().equals(id)) {
            throw new AccessDeniedException("You can only modify your own password");
        }
        changePasswordUseCase.changePassword(new ChangePasswordCommand(
                id,
                request.getCurrentPassword(),
                request.getNewPassword(),
                request.getConfirmPassword()
        ));
        log.info("Password updated successfully for userId={}", id);
        return ResponseEntity.ok(ApiResponse.success("Password updated"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id, Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        log.info("Delete user request received for userId={} by admin={}", id, actingUser.getUserName());
        deleteUserUseCase.delete(id);
        log.info("User {} deleted successfully by admin={}", id, actingUser.getUserName());
        return ResponseEntity.ok(ApiResponse.success("Utilisateur supprimé"));
    }

    @PutMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDto>> activate(@PathVariable Long id) {
        User activated = activateUserUseCase.activate(id);
        log.info("User {} activated successfully", id);
        return ResponseEntity.ok(ApiResponse.success("Utilisateur activé", UserDto.from(activated)));
    }

    @PutMapping("/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ResponseEntity<ApiResponse<UserDto>> deactivate(@PathVariable Long id) {
        User deactivated = deactivateUserUseCase.deactivate(id);
        log.info("User {} deactivated successfully", id);
        return ResponseEntity.ok(ApiResponse.success("Utilisateur désactivé", UserDto.from(deactivated)));
    }

    private Role parseRole(String role) {
        if (role == null || role.isBlank()) {
            throw new InvalidRequestException("The role is required for creating an account via this endpoint");
        }
        try {
            return Role.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("Invalid role : " + role);
        }
    }

}
