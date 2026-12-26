package mz.co.zelaurbana.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import mz.co.zelaurbana.entity.Role;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByNameIgnoreCase(String name);

    @EntityGraph(attributePaths = { "permissions", "responsibleEntity" })
    Optional<Role> findByNameIgnoreCaseAndResponsibleEntityIsNull(String name);

    @EntityGraph(attributePaths = { "permissions", "responsibleEntity" })
    List<Role> findAll();

    @EntityGraph(attributePaths = { "permissions", "responsibleEntity" })
    Optional<Role> findWithPermissionsByRoleId(Long roleId);

    @EntityGraph(attributePaths = { "permissions", "responsibleEntity" })
    Optional<Role> findWithPermissionsByNameIgnoreCase(String name);

    List<Role> findByResponsibleEntity_ResponsibleId(Long responsibleId);

    boolean existsByNameIgnoreCaseAndResponsibleEntityIsNull(String name);

    boolean existsByNameIgnoreCaseAndResponsibleEntity_ResponsibleId(String name, Long responsibleId);
}
