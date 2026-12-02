package ken.vivid.application.service.auth;

import ken.vivid.domain.exception.ForbiddenOperationException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.domain.exception.ResourceNotFoundException;
import ken.vivid.domain.exception.auth.InvalidCredentialsException;
import ken.vivid.domain.exception.auth.PasswordMismatchException;
import ken.vivid.domain.exception.auth.UserAlreadyExistsException;
import ken.vivid.application.port.input.auth.updateUser.ChangePasswordCommand;
import ken.vivid.application.port.input.auth.updateUser.PatchCommand;
import ken.vivid.application.port.input.auth.updateUser.UpdateCommand;
import ken.vivid.application.port.output.auth.DeleteUser;
import ken.vivid.application.port.output.auth.LoadUser;
import ken.vivid.application.port.output.auth.PasswordEncoder;
import ken.vivid.application.port.output.auth.SaveUser;
import ken.vivid.domain.dto.Role;
import ken.vivid.domain.entities.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static ken.vivid.support.UserTestBuilder.aUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Unit tests for {@link UserService}: profile update, password change
 * and account deletion, with mocked output ports.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("UserService (application)")
class UserServiceTest {

    @Mock
    private LoadUser loadUser;
    @Mock
    private SaveUser saveUser;
    @Mock
    private DeleteUser deleteUser;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Captor
    private ArgumentCaptor<User> userCaptor;

    @Nested
    @DisplayName("Update")
    class Update {

        @Test
        @DisplayName("Fails when the target user does not exist")
        void updateShouldThrowWhenTargetUserNotFound() {
            given(loadUser.loadById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.update(command(99L, "marc@vividela.cm", "mkemgang")))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Rejects a new email already used by another account")
        void updateShouldThrowWhenNewEmailIsAlreadyTaken() {
            User target = aUser().withId(1L).withEmail("old@vividela.cm").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(loadUser.existsByEmail("new@vividela.cm")).willReturn(true);

            assertThatThrownBy(() -> userService.update(command(1L, "new@vividela.cm", "mkemgang")))
                    .isInstanceOf(UserAlreadyExistsException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Rejects a new user name already taken")
        void updateShouldThrowWhenNewUserNameIsAlreadyTaken() {
            User target = aUser().withId(1L)
                    .withEmail("marc@vividela.cm").withUserName("mkemgang").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(loadUser.existsByUserName("other")).willReturn(true);

            // email unchanged: only the username uniqueness check should fire
            assertThatThrownBy(() -> userService.update(command(1L, "marc@vividela.cm", "other")))
                    .isInstanceOf(UserAlreadyExistsException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Skips uniqueness checks when email and user name are unchanged")
        void updateShouldSkipUniquenessChecksWhenIdentifiersAreUnchanged() {
            User target = aUser().withId(1L)
                    .withEmail("marc@vividela.cm").withUserName("mkemgang").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            userService.update(command(1L, "marc@vividela.cm", "mkemgang"));

            verify(loadUser, never()).existsByEmail(any());
            verify(loadUser, never()).existsByUserName(any());
        }

        @Test
        @DisplayName("Applies new profile fields and persists the user")
        void updateShouldApplyNewProfileFieldsAndSave() {
            User target = aUser().withId(1L)
                    .withEmail("marc@vividela.cm").withUserName("mkemgang")
                    .withFirstName("Marc").withLastName("Kemgang").withPhone("690000000").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            UpdateCommand command = new UpdateCommand(1L, Role.ADMIN, "Bertrand", "Kenmoe",
                    "mkemgang", "marc@vividela.cm", "699111222");

            User updated = userService.update(command);

            verify(saveUser).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getFirstName()).isEqualTo("Bertrand");
            assertThat(userCaptor.getValue().getLastName()).isEqualTo("Kenmoe");
            assertThat(userCaptor.getValue().getPhone()).isEqualTo("699111222");
            assertThat(updated.getFirstName()).isEqualTo("Bertrand");
        }

        @Test
        @DisplayName("Does not change either role or password")
        void updateShouldNotChangeRoleOrPassword() {
            User target = aUser().withId(1L).withRole(Role.EMPLOYEE)
                    .withEmail("marc@vividela.cm").withUserName("mkemgang")
                    .withPassword("existingHash").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User updated = userService.update(
                    new UpdateCommand(1L, Role.CUSTOMER, "Marc", "Kemgang",
                            "mkemgang", "marc@vividela.cm", "690000000"));

            assertThat(updated.getRole()).isEqualTo(Role.EMPLOYEE);
            assertThat(updated.getPassword()).isEqualTo("existingHash");
            verifyNoInteractions(passwordEncoder);
        }

        @Test
        @DisplayName("Forbids a manager from modifying an administrator")
        void updateShouldForbidManagerToModifyAdmin() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));

            assertThatThrownBy(() -> userService.update(new UpdateCommand(1L, Role.MANAGER, "Marc", "Kemgang",
                    "mkemgang", "marc@vividela.cm", "690000000")))
                    .isInstanceOf(ForbiddenOperationException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Rejects a new phone number already used by another account")
        void updateShouldThrowWhenNewPhoneIsAlreadyTaken() {
            User target = aUser().withId(1L).withPhone("690000000").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(loadUser.existsByPhone("699999999")).willReturn(true);

            assertThatThrownBy(() -> userService.update(new UpdateCommand(1L, Role.ADMIN, "Marc", "Kemgang",
                    "ken47", "marc@vividela.cm", "699999999")))
                    .isInstanceOf(UserAlreadyExistsException.class);

            verifyNoInteractions(saveUser);
        }

        private UpdateCommand command(Long targetId, String email, String userName) {
            return new UpdateCommand(targetId, Role.ADMIN, "Marc", "Kemgang", userName, email, "690000000");
        }
    }

    @Nested
    @DisplayName("Patch")
    class Patch {

        @Test
        @DisplayName("Leaves fields that are not provided unchanged")
        void patchShouldKeepFieldsNotProvided() {
            User target = aUser().withId(1L).withRole(Role.EMPLOYEE).withFirstName("Marc")
                    .withEmail("marc@vividela.cm").withPhone("690000000").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User updated = userService.patch(new PatchCommand(1L, null, null, "Kenmoe", null, null, null));

            assertThat(updated.getLastName()).isEqualTo("Kenmoe");
            assertThat(updated.getFirstName()).isEqualTo("Marc");
            assertThat(updated.getRole()).isEqualTo(Role.EMPLOYEE);
            assertThat(updated.getPhone()).isEqualTo("690000000");
        }

        @Test
        @DisplayName("Applies the role when provided")
        void patchShouldApplyRole() {
            User target = aUser().withId(1L).withRole(Role.CUSTOMER).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User updated = userService.patch(new PatchCommand(1L, Role.MANAGER, null, null, null, null, null));

            assertThat(updated.getRole()).isEqualTo(Role.MANAGER);
        }

        @Test
        @DisplayName("Rejects removing the admin role from the last administrator")
        void patchShouldRejectDemotingLastAdministrator() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));
            given(loadUser.countByRole(Role.ADMIN)).willReturn(1L);

            assertThatThrownBy(() -> userService.patch(new PatchCommand(1L, Role.MANAGER, null, null, null, null, null)))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Rejects a username already taken by another account")
        void patchShouldRejectTakenUserName() {
            User target = aUser().withId(1L).withUserName("ken47").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(target));
            given(loadUser.existsByUserName("other")).willReturn(true);

            assertThatThrownBy(() -> userService.patch(new PatchCommand(1L, null, null, null, "other", null, null)))
                    .isInstanceOf(UserAlreadyExistsException.class);

            verifyNoInteractions(saveUser);
        }
    }

    @Nested
    @DisplayName("Change Password")
    class ChangePassword {

        @Test
        @DisplayName("Fails when the user does not exist")
        void changePasswordShouldThrowWhenUserNotFound() {
            given(loadUser.loadById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.changePassword(
                    new ChangePasswordCommand(99L, "old", "new", "new")))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveUser, passwordEncoder);
        }

        @Test
        @DisplayName("Fails when the current password is wrong")
        void changePasswordShouldThrowWhenCurrentPasswordIsWrong() {
            User user = aUser().withId(1L).withPassword("existingHash").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(user));
            given(passwordEncoder.matches("wrong", "existingHash")).willReturn(false);

            assertThatThrownBy(() -> userService.changePassword(
                    new ChangePasswordCommand(1L, "wrong", "new", "new")))
                    .isInstanceOf(InvalidCredentialsException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Fails when the confirmation does not match the new password")
        void changePasswordShouldThrowWhenConfirmationDoesNotMatch() {
            User user = aUser().withId(1L).withPassword("existingHash").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(user));
            given(passwordEncoder.matches("old", "existingHash")).willReturn(true);

            assertThatThrownBy(() -> userService.changePassword(
                    new ChangePasswordCommand(1L, "old", "new", "different")))
                    .isInstanceOf(PasswordMismatchException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Hashes the new password and persists the user")
        void changePasswordShouldHashAndSaveTheNewPassword() {
            User user = aUser().withId(1L).withPassword("existingHash").build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(user));
            given(passwordEncoder.matches("old", "existingHash")).willReturn(true);
            given(passwordEncoder.hash("new")).willReturn("newHash");
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User result = userService.changePassword(
                    new ChangePasswordCommand(1L, "old", "new", "new"));

            assertThat(result.getPassword()).isEqualTo("newHash");
            verify(saveUser).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getPassword()).isEqualTo("newHash");
        }
    }

    @Nested
    @DisplayName("Delete")
    class Delete {

        @Test
        @DisplayName("Fails when the user does not exist")
        void deleteShouldThrowWhenUserNotFound() {
            given(loadUser.loadById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.delete(99L))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(deleteUser);
        }

        @Test
        @DisplayName("Rejects deletion of the last administrator")
        void deleteShouldThrowWhenDeletingTheLastAdministrator() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));
            given(loadUser.countByRole(Role.ADMIN)).willReturn(1L);

            assertThatThrownBy(() -> userService.delete(1L))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("last administrator");

            verifyNoInteractions(deleteUser);
        }

        @Test
        @DisplayName("Allows removing an administrator when another one remains")
        void deleteShouldAllowRemovingAnAdministratorWhenAnotherOneRemains() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));
            given(loadUser.countByRole(Role.ADMIN)).willReturn(2L);

            userService.delete(1L);

            verify(deleteUser).delete(1L);
        }

        @Test
        @DisplayName("Removes a non-administrator without counting administrators")
        void deleteShouldRemoveANonAdministratorWithoutCountingAdmins() {
            User employee = aUser().withId(5L).withRole(Role.EMPLOYEE).build();
            given(loadUser.loadById(5L)).willReturn(Optional.of(employee));

            userService.delete(5L);

            verify(deleteUser).delete(5L);
            verify(loadUser, never()).countByRole(any());
        }
    }

    @Nested
    @DisplayName("Activation")
    class Activation {

        @Test
        @DisplayName("Fails when the user does not exist")
        void activateShouldThrowWhenUserNotFound() {
            given(loadUser.loadById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.activate(99L))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Reactivates an inactive user and saves it")
        void activateShouldSetActiveAndSave() {
            User inactive = aUser().withId(5L).inactive().build();
            given(loadUser.loadById(5L)).willReturn(Optional.of(inactive));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User result = userService.activate(5L);

            assertThat(result.getActive()).isTrue();
            verify(saveUser).save(userCaptor.capture());
            assertThat(userCaptor.getValue().getActive()).isTrue();
        }
    }

    @Nested
    @DisplayName("Deactivation")
    class Deactivation {

        @Test
        @DisplayName("Fails when the user does not exist")
        void deactivateShouldThrowWhenUserNotFound() {
            given(loadUser.loadById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> userService.deactivate(99L))
                    .isInstanceOf(ResourceNotFoundException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Deactivates a customer and saves it")
        void deactivateShouldSetInactiveAndSave() {
            User customer = aUser().withId(5L).withRole(Role.CUSTOMER).build();
            given(loadUser.loadById(5L)).willReturn(Optional.of(customer));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User result = userService.deactivate(5L);

            assertThat(result.getActive()).isFalse();
            verify(loadUser, never()).loadAllUsers();
        }

        @Test
        @DisplayName("Rejects deactivation of the last active administrator")
        void deactivateShouldRejectLastActiveAdministrator() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));
            given(loadUser.loadAllUsers()).willReturn(java.util.List.of(admin));

            assertThatThrownBy(() -> userService.deactivate(1L))
                    .isInstanceOf(InvalidRequestException.class)
                    .hasMessageContaining("last active administrator");

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Ignores inactive administrators when counting the remaining ones")
        void deactivateShouldRejectWhenOtherAdministratorIsInactive() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            User disabledAdmin = aUser().withId(2L).withRole(Role.ADMIN).inactive().build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));
            given(loadUser.loadAllUsers()).willReturn(java.util.List.of(admin, disabledAdmin));

            assertThatThrownBy(() -> userService.deactivate(1L))
                    .isInstanceOf(InvalidRequestException.class);

            verifyNoInteractions(saveUser);
        }

        @Test
        @DisplayName("Deactivates an administrator when another active one remains")
        void deactivateShouldAllowAdministratorWhenAnotherActiveRemains() {
            User admin = aUser().withId(1L).withRole(Role.ADMIN).build();
            User otherAdmin = aUser().withId(2L).withRole(Role.ADMIN).build();
            given(loadUser.loadById(1L)).willReturn(Optional.of(admin));
            given(loadUser.loadAllUsers()).willReturn(java.util.List.of(admin, otherAdmin));
            given(saveUser.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

            User result = userService.deactivate(1L);

            assertThat(result.getActive()).isFalse();
        }
    }
}
