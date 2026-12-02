package ken.vivid.adapter.output.persistence.adapter.auth;

import ken.vivid.adapter.output.persistence.jpaEntities.auth.UserJpaEntity;
import ken.vivid.adapter.output.persistence.jpaRepositories.auth.UserJpaRepository;
import ken.vivid.application.port.output.auth.DeleteUser;
import ken.vivid.application.port.output.auth.LoadUser;
import ken.vivid.application.port.output.auth.SaveUser;
import ken.vivid.domain.entities.User;
import ken.vivid.domain.dto.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserPersistenceAdapter implements LoadUser, SaveUser, DeleteUser {

    private final UserJpaRepository jpaRepository;

    @Override
    public Optional<User> loadByEmailOrUserName(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        String normalized = identifier.trim();
        if (normalized.contains("@")) {
            normalized = normalized.toLowerCase();
        }
        log.debug("Loading user by identifier={}", normalized);
        return jpaRepository.findByEmailOrUserName(normalized).map(this::toDomain);
    }

    @Override
    public Optional<User> loadById(Long id) {
        log.debug("Loading user by id={}", id);
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<User> loadByUserName(String userName) {
        log.debug("Loading user by username={}", userName);
        return jpaRepository.findByUserName(userName).map(this::toDomain);
    }

    @Override
    public List<User> loadAllUsers() {
        log.debug("Loading all users");
        return jpaRepository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByEmail(String email) {
        if (email == null || email.isBlank()) return false;
        boolean exists = jpaRepository.existsByEmail(email.trim().toLowerCase());
        log.debug("Email existence check for {} => {}", email, exists);
        return exists;
    }

    @Override
    public boolean existsByUserName(String userName) {
        if (userName == null || userName.isBlank()) return false;
        boolean exists = jpaRepository.existsByUserName(userName.trim());
        log.debug("Username existence check for {} => {}", userName, exists);
        return exists;
    }

    @Override
    public boolean existsByPhone(String phone) {
        if (phone == null || phone.isBlank()) return false;
        boolean exists = jpaRepository.existsByPhone(phone.trim());
        log.debug("Phone existence check => {}", exists);
        return exists;
    }

    @Override
    public long countByRole(Role role) {
        long count = jpaRepository.countByRole(role);
        log.debug("Counted {} user(s) for role={}", count, role);
        return count;
    }

    @Override
    public Optional<User> loadByEmail(String email) {
        if (email == null) return Optional.empty();
        return jpaRepository.findByEmail(email.trim().toLowerCase()).map(this::toDomain);
    }

    @Override
    public User save(User user) {
        log.info("Persisting user {} ({})", user.getUserName(), user.getEmail());
        UserJpaEntity saved = jpaRepository.save(toEntity(user));
        return toDomain(saved);
    }

    @Override
    public void delete(Long id) {
        log.info("Deleting user with id={}", id);
        jpaRepository.deleteById(id);
    }

    private User toDomain(UserJpaEntity entity) {
        return User.restoreUser(
                entity.getId(),
                entity.getRole(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getUserName(),
                entity.getPhone(),
                entity.getEmail(),
                entity.getHashedPassword(),
                entity.isEnabled(),
                entity.getLoyaltyPoints()
        );
    }

    private UserJpaEntity toEntity(User user) {
        return UserJpaEntity.builder()
                .id(user.getId())
                .email(user.getEmail())
                .hashedPassword(user.getPassword())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .userName(user.getUserName())
                .phone(user.getPhone())
                .role(user.getRole())
                .loyaltyPoints(user.getLoyaltyPoints() != null ? user.getLoyaltyPoints() : 0)
                .enabled(Boolean.TRUE.equals(user.getActive()))
                .build();
    }
}