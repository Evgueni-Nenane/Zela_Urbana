package mz.co.zelaurbana.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    @Override
    @EntityGraph(attributePaths = { "role", "role.permissions", "responsibleEntity", "derivation", "team" })
    List<User> findAll();

    @Override
    @EntityGraph(attributePaths = { "role", "role.permissions", "responsibleEntity", "derivation", "team" })
    Optional<User> findById(Long id);

    @EntityGraph(attributePaths = { "role", "role.permissions", "responsibleEntity", "responsibleEntity.headUser",
            "derivation", "team" })
    @Query("select u from User u where u.userId = :userId")
    Optional<User> findWithAccessById(@Param("userId") Long userId);

    @EntityGraph(attributePaths = { "role", "role.permissions", "responsibleEntity", "derivation", "team" })
    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = { "role", "role.permissions", "responsibleEntity", "derivation", "team" })
    List<User> findByResponsibleEntity_ResponsibleId(Long responsibleId);

    boolean existsByDerivation_DerivationId(Long derivationId);

    long countByRole_RoleId(Long roleId);

    boolean existsByTeam_TeamId(Long teamId);
}
