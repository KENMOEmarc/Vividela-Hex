package ken.vivid.application.service.auth;

import ken.vivid.application.port.input.auth.GetCurrentUserUseCase;
import ken.vivid.application.port.input.auth.saveUser.LoginCommand;
import ken.vivid.application.port.input.auth.saveUser.LoginUseCase;
import ken.vivid.application.port.input.auth.LogoutUseCase;
import ken.vivid.application.port.input.auth.saveUser.RegisterUseCase;
import ken.vivid.application.port.input.auth.saveUser.StoreCommand;
import ken.vivid.domain.exception.auth.InvalidCredentialsException;
import ken.vivid.domain.exception.auth.PasswordMismatchException;
import ken.vivid.domain.exception.auth.UserAlreadyExistsException;
import ken.vivid.domain.exception.InvalidRequestException;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.application.port.output.auth.*;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.domain.entities.AuthResult;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.dto.Role;
import ken.vivid.domain.event.UserRegistered;

public class AuthService implements LoginUseCase,
        LogoutUseCase, RegisterUseCase, GetCurrentUserUseCase {

    private final LoadUser loadUser;
    private final SaveUser saveUser;
    private final PasswordEncoder passwordEncoder;
    private final TokenGenerator tokenGenerator;
    private final TokenBlacklist tokenBlacklist;
    private final TransactionRunner transactionRunner;
    private final PublishDomainEvent publishDomainEvent;

    public AuthService(LoadUser loadUser, SaveUser saveUser, PasswordEncoder passwordEncoder, TokenGenerator tokenGenerator,
                       TokenBlacklist tokenBlacklist, TransactionRunner transactionRunner,
                       PublishDomainEvent publishDomainEvent) {
        this.loadUser = loadUser;
        this.saveUser = saveUser;
        this.passwordEncoder = passwordEncoder;
        this.tokenGenerator = tokenGenerator;
        this.tokenBlacklist = tokenBlacklist;
        this.transactionRunner = transactionRunner;
        this.publishDomainEvent = publishDomainEvent;
    }

    @Override
    public User getCurrentUser(String email) {
        String identifier = normalizeIdentifier(email);
        return loadUser.loadByEmailOrUserName(identifier)
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));
    }

    @Override
    public AuthResult login(LoginCommand loginCommand) {
        if (loginCommand == null || loginCommand.email() == null || loginCommand.email().isBlank()
                || loginCommand.rawPassword() == null || loginCommand.rawPassword().isBlank()) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String identifier = normalizeIdentifier(loginCommand.email());
        User user = loadUser.loadByEmailOrUserName(identifier)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(loginCommand.rawPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new InvalidCredentialsException("User is not active");
        }

        String token = tokenGenerator.generateToken(user);
        return new AuthResult(token, tokenGenerator.getExpirationMillis(), user);
    }

    @Override
    public void logout(String token) {
        tokenBlacklist.revoke(token);
    }

    @Override
    public AuthResult register(StoreCommand input) {
        StoreCommand storeCommand = normalize(input);
        ensureRegistrationAllowed(storeCommand);

        User newUser = User.createUser(
                storeCommand.id(),
                Role.CUSTOMER,
                storeCommand.firstName(),
                storeCommand.lastName(),
                storeCommand.userName(),
                storeCommand.phone(),
                storeCommand.email(),
                passwordEncoder.hash(storeCommand.rawPassword())
        );

        User savedUser = transactionRunner.inTransaction(() -> saveAndPublish(newUser));
        String token = tokenGenerator.generateToken(savedUser);
        return new AuthResult(token, tokenGenerator.getExpirationMillis(), savedUser);
    }

    @Override
    public User store(StoreCommand input) {
        StoreCommand storeCommand = normalize(input);
        ensureRegistrationAllowed(storeCommand);

        User newUser = User.createUser(
                storeCommand.id(),
                storeCommand.role(),
                storeCommand.firstName(),
                storeCommand.lastName(),
                storeCommand.userName(),
                storeCommand.phone(),
                storeCommand.email(),
                passwordEncoder.hash(storeCommand.rawPassword())
        );

        return transactionRunner.inTransaction(() -> saveAndPublish(newUser));
    }

    private User saveAndPublish(User user) {
        User saved = saveUser.save(user);
        publishDomainEvent.publish(new UserRegistered(saved.getId()));
        return saved;
    }

    private StoreCommand normalize(StoreCommand input) {
        if (input == null) {
            throw new InvalidRequestException("Registration data is required");
        }
        return new StoreCommand(
                input.id(),
                input.firstName() == null ? null : input.firstName().trim(),
                input.lastName() == null ? null : input.lastName().trim(),
                normalizeUsername(input.userName()),
                normalizeEmail(input.email()),
                input.phone() == null ? null : input.phone().trim(),
                input.rawPassword(),
                input.confirmPassword(),
                input.role()
        );
    }

    private String normalizeIdentifier(String identifier) {
        String normalized = identifier == null ? "" : identifier.trim();
        return normalized.contains("@") ? normalized.toLowerCase() : normalized;
    }

    private String normalizeUsername(String username) {
        return username == null ? null : username.trim();
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    private void ensureRegistrationAllowed(StoreCommand storeCommand) {
        if (storeCommand.rawPassword() == null || storeCommand.confirmPassword() == null
                || !storeCommand.rawPassword().equals(storeCommand.confirmPassword())) {
            throw new PasswordMismatchException("Password and confirmation do not match");
        }
        if (loadUser.existsByEmail(storeCommand.email())) {
            throw new UserAlreadyExistsException("An account already exists with this email : " + storeCommand.email());
        }
        if (loadUser.existsByUserName(storeCommand.userName())) {
            throw new UserAlreadyExistsException("An account already exists with this username : " + storeCommand.userName());
        }
    }
}