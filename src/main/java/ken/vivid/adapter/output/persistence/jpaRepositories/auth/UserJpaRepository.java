package ken.vivid.adapter.output.persistence.jpaRepositories.auth;

import ken.vivid.adapter.output.persistence.jpaEntities.auth.UserJpaEntity;
import ken.vivid.domain.dto.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, Long> {

    Optional<UserJpaEntity> findByUserName(String userName);

    @Query("SELECT u FROM UserJpaEntity u WHERE LOWER(u.email) = LOWER(:identifier) OR u.userName = :identifier")
    Optional<UserJpaEntity> findByEmailOrUserName(@Param("identifier") String identifier);

    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM UserJpaEntity u WHERE LOWER(u.email) = LOWER(:email)")
    boolean existsByEmail(@Param("email") String email);

    boolean existsByUserName(String userName);

    boolean existsByPhone(String phone);

    long countByRole(Role role);

    @Query("SELECT u FROM UserJpaEntity u WHERE LOWER(u.email) = LOWER(:email)")
    Optional<UserJpaEntity> findByEmail(@Param("email") String email);
}