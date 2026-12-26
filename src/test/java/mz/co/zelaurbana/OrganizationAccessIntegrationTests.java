package mz.co.zelaurbana;

import java.util.List;

import org.junit.jupiter.api.Test;

import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.PermissionResponse;
import mz.co.zelaurbana.dto.RegisterRequest;
import mz.co.zelaurbana.dto.ResponsibleEntityResponse;
import mz.co.zelaurbana.dto.RoleRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.ScopeResponse;
import mz.co.zelaurbana.dto.TeamLeaderRequest;
import mz.co.zelaurbana.dto.TeamResponse;
import mz.co.zelaurbana.dto.UpdateUserRequest;
import mz.co.zelaurbana.dto.UserOrganizationRequest;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.entity.StatusHistory;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.service.UserService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrganizationAccessIntegrationTests extends InstitutionalIntegrationTest {

    @Test
    void scopeMustIdentifyExactlyOneTerritoryLevel() {
        Category category = createCategory("Iluminação");
        EntitySetup entity = createEntity("Entidade Âmbito", category.getCategoryId(),
                districtScope(geo.districtId()));

        assertEquals(1, entity.response().scopes().size());
        ScopeResponse scope = entity.response().scopes().get(0);
        assertEquals("DISTRICT", scope.level());
        assertEquals(geo.districtId(), scope.districtId());
        assertEquals(geo.provinceId(), scope.provinceId());

        assertThrows(BadRequestException.class, () -> responsibleEntityService.addScope(
                adminId, entity.id(), new ScopeRequest(geo.provinceId(), geo.districtId(), null, null)));
        assertThrows(BadRequestException.class, () -> responsibleEntityService.addScope(
                adminId, entity.id(), new ScopeRequest(null, null, null, null)));
    }

    @Test
    void entityHeadBuildsStructureAndEntityRolesWithinAllowedPermissions() {
        Category category = createCategory("Resíduos");
        EntitySetup entity = createEntity("Entidade Estrutura", category.getCategoryId(),
                districtScope(geo.districtId()));
        Long headId = entity.headUserId();

        DerivationResponse street = createDerivation(entity.id(), headId, "Bairro");
        DerivationResponse withScope = derivationService.addScope(headId, street.id(),
                neighborhoodScope(geo.maioNeighborhoodId()));
        assertEquals("NEIGHBORHOOD", withScope.scopes().get(0).level());

        DerivationResponse other = createDerivation(entity.id(), headId, "Outro Bairro");
        assertThrows(ConflictException.class, () -> derivationService.addScope(
                headId, other.id(), neighborhoodScope(geo.maioNeighborhoodId())));
        assertThrows(BadRequestException.class, () -> derivationService.addScope(
                headId, other.id(), districtScope(geo.otherDistrictId())));

        RoleResponse role = createEntityRole(entity.id(), headId, "Respondente",
                "RESPOND_ASSIGNED_OCCURRENCE");
        assertEquals(entity.id(), role.entityId());
        assertFalse(role.systemRole());
        assertTrue(role.permissions().stream()
                .allMatch(permission -> permission.name().equals("RESPOND_ASSIGNED_OCCURRENCE")));

        assertThrows(BadRequestException.class, () -> roleService.createEntityRole(
                headId, entity.id(), new RoleRequest("Gestor Global", "Não permitido",
                        permissionIds("MANAGE_USERS"))));
        assertThrows(ForbiddenException.class, () -> roleService.createGlobalRole(
                headId, new RoleRequest("Global pelo Chefe", "Não permitido",
                        permissionIds("VIEW_ALL_OCCURRENCES"))));

        List<PermissionResponse> headPermissions = roleService.listPermissions(headId);
        assertFalse(headPermissions.isEmpty());
        assertTrue(headPermissions.stream().allMatch(PermissionResponse::entityAssignable));
        assertFalse(headPermissions.stream().anyMatch(item -> item.name().equals("MANAGE_USERS")));

        List<PermissionResponse> adminPermissions = roleService.listPermissions(adminId);
        assertEquals(12, adminPermissions.size());
        assertTrue(adminPermissions.stream().anyMatch(item -> item.name().equals("MANAGE_USERS")));
    }

    @Test
    void entityHeadManagesOwnUsersAndCannotReachAnotherEntity() {
        Category category = createCategory("Água");
        EntitySetup entityA = createEntity("Entidade A", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup entityB = createEntity("Entidade B", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));
        RoleResponse roleA = createEntityRole(entityA.id(), entityA.headUserId(), "Respondente A",
                "RESPOND_ASSIGNED_OCCURRENCE");
        RoleResponse roleB = createEntityRole(entityB.id(), entityB.headUserId(), "Respondente B",
                "RESPOND_ASSIGNED_OCCURRENCE");

        User userA = createEntityUser(entityA.headUserId(), entityA.id(), "UtilizadorA",
                roleA.id(), null, null);
        assertEquals(entityA.id(), userA.getResponsibleEntity().getResponsibleId());
        assertEquals(roleA.id(), userA.getRole().getRoleId());

        RoleResponse globalRole = createGlobalRole("LIVRE_1",
                "VIEW_ALL_OCCURRENCES");
        assertThrows(ForbiddenException.class, () -> userService.createUser(
                entityA.headUserId(), new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Nome", "Global", "global@teste.mz", "840000000", "Password1",
                        globalRole.id(), null, null, null, true)));
        assertThrows(BadRequestException.class, () -> userService.createUser(
                entityA.headUserId(), new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Nome", "Outra", "outra@teste.mz", "840000000", "Password1",
                        roleB.id(), null, null, null, true)));

        User userB = createEntityUser(entityB.headUserId(), entityB.id(), "UtilizadorB",
                roleB.id(), null, null);
        assertThrows(ForbiddenException.class, () -> userService.updateUser(
                entityA.headUserId(), userB.getUserId(),
                new UpdateUserRequest("Alterado", null, null, null, null, null, null)));
        assertThrows(ForbiddenException.class, () -> userService.deleteUser(
                entityA.headUserId(), userB.getUserId()));

        userService.deleteUser(entityA.headUserId(), userA.getUserId());
        assertTrue(userRepository.findById(userA.getUserId()).isEmpty());
        assertTrue(userRepository.findById(userB.getUserId()).isPresent());
    }

    @Test
    void entityCreationRequiresHeadWithoutSystemRole() {
        Category category = createCategory("Drenagem");
        User citizen = userService.registerCitizen(new RegisterRequest(
                "Cidadão", "Teste", "cidadao.head@teste.mz", "840000000", "Password1"));

        assertThrows(BadRequestException.class, () -> responsibleEntityService.create(adminId,
                new mz.co.zelaurbana.dto.CreateResponsibleEntityRequest(
                        "Entidade Inválida", "840000000", "invalida@teste.mz",
                        List.of(category.getCategoryId()), citizen.getUserId())));
        assertThrows(BadRequestException.class, () -> responsibleEntityService.create(adminId,
                new mz.co.zelaurbana.dto.CreateResponsibleEntityRequest(
                        "Entidade Admin", "840000000", "admin.entity@teste.mz",
                        List.of(category.getCategoryId()), adminId)));
    }

    @Test
    void userOrganizationRespectsTeamDerivationAndEntityRules() {
        Category category = createCategory("Vias");
        EntitySetup entityA = createEntity("Entidade Organização", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup entityB = createEntity("Entidade Organização B", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));
        RoleResponse roleA = createEntityRole(entityA.id(), entityA.headUserId(), "Operacional",
                "RESPOND_ASSIGNED_OCCURRENCE");
        DerivationResponse derivation1 = createDerivation(entityA.id(), entityA.headUserId(), "D1");
        DerivationResponse derivation2 = createDerivation(entityA.id(), entityA.headUserId(), "D2");
        TeamResponse team1 = createTeam(derivation1.id(), entityA.headUserId(), "Equipa 1");
        TeamResponse team2 = createTeam(derivation2.id(), entityA.headUserId(), "Equipa 2");
        DerivationResponse derivationB = createDerivation(entityB.id(), entityB.headUserId(), "DB");
        TeamResponse teamB = createTeam(derivationB.id(), entityB.headUserId(), "Equipa B");

        User user = createEntityUser(entityA.headUserId(), entityA.id(), "Operacional",
                roleA.id(), null, null);

        User placed = userService.updateOrganization(entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(null, team1.id()));
        assertEquals(team1.id(), placed.getTeam().getTeamId());
        assertEquals(derivation1.id(), placed.getDerivation().getDerivationId());

        teamService.assignLeader(entityA.headUserId(), team1.id(),
                new TeamLeaderRequest(user.getUserId()));
        User moved = userService.updateOrganization(entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(null, team2.id()));
        assertEquals(team2.id(), moved.getTeam().getTeamId());
        assertEquals(derivation2.id(), moved.getDerivation().getDerivationId());
        TeamResponse team1AfterMove = teamService.listByDerivation(entityA.headUserId(), derivation1.id())
                .stream().filter(item -> item.id().equals(team1.id())).findFirst().orElseThrow();
        assertNull(team1AfterMove.leaderId());

        assertThrows(BadRequestException.class, () -> userService.updateOrganization(
                entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(derivation1.id(), team2.id())));
        assertThrows(BadRequestException.class, () -> userService.updateOrganization(
                entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(derivationB.id(), null)));
        assertThrows(BadRequestException.class, () -> userService.updateOrganization(
                entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(null, teamB.id())));

        User citizen = userService.registerCitizen(new RegisterRequest(
                "Cidadão", "Sem Entidade", "cidadao.org@teste.mz", "840000000", "Password1"));
        assertNull(citizen.getResponsibleEntity());
        assertThrows(BadRequestException.class, () -> userService.updateOrganization(
                adminId, citizen.getUserId(), new UserOrganizationRequest(null, team1.id())));
        assertThrows(BadRequestException.class, () -> userService.createUser(adminId,
                new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Sem", "Entidade", "sem.entidade@teste.mz", "840000000", "Password1",
                        createGlobalRole("GLOBAL_SEM_ENTIDADE").id(), null, null, team1.id(), true)));

        User headPlaced = userService.updateOrganization(entityA.headUserId(), entityA.headUserId(),
                new UserOrganizationRequest(derivation1.id(), null));
        assertEquals(derivation1.id(), headPlaced.getDerivation().getDerivationId());
    }

    @Test
    void userTransferPreservesHistoryAndClearsTeamLeadership() {
        Category category = createCategory("Mobilidade");
        EntitySetup entityA = createEntity("Entidade Transferência A", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup entityB = createEntity("Entidade Transferência B", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));

        DerivationResponse derivation = createDerivation(entityA.id(), entityA.headUserId(), "D");
        derivationService.addScope(entityA.headUserId(), derivation.id(),
                districtScope(geo.districtId()));
        TeamResponse team = createTeam(derivation.id(), entityA.headUserId(), "Equipa");

        RoleResponse leaderRole = createEntityRole(entityA.id(), entityA.headUserId(), "Chefe Equipa",
                "RESPOND_ASSIGNED_OCCURRENCE", "VIEW_TEAM_OCCURRENCES", "UPDATE_OCCURRENCE_STATUS");
        RoleResponse managerRole = createEntityRole(entityA.id(), entityA.headUserId(), "Gestor",
                "TRIAGE_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES");
        RoleResponse roleB = createEntityRole(entityB.id(), entityB.headUserId(), "Operacional B",
                "RESPOND_ASSIGNED_OCCURRENCE");

        User leader = createEntityUser(entityA.headUserId(), entityA.id(), "Líder",
                leaderRole.id(), null, team.id());
        teamService.assignLeader(entityA.headUserId(), team.id(),
                new TeamLeaderRequest(leader.getUserId()));
        User manager = createEntityUser(entityA.headUserId(), entityA.id(), "Gestor",
                managerRole.id(), derivation.id(), null);

        Occurrence occurrence = createOccurrenceAt(category, false);
        assertEquals(entityA.id(), occurrence.getResponsibleEntity().getResponsibleId());
        assignmentService.respond(leader.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.RespondAssignmentRequest(true, null, null));
        assignmentService.selectTeam(manager.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.SelectTeamRequest(team.id()));
        assignmentService.updateStatus(leader.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest(
                        OccurrenceStatus.IN_PROGRESS, "Em execução"));

        List<StatusHistory> beforeTransfer = statusHistoryRepository
                .findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(occurrence.getOccurrenceId());
        assertEquals(1, beforeTransfer.size());
        assertEquals(leader.getUserId(), beforeTransfer.get(0).getChangedBy().getUserId());

        User transferred = userService.updateUser(adminId, leader.getUserId(),
                new UpdateUserRequest(null, null, null, null,
                        roleB.id(), entityB.id(), null));
        assertEquals(entityB.id(), transferred.getResponsibleEntity().getResponsibleId());
        assertEquals(roleB.id(), transferred.getRole().getRoleId());
        assertNull(transferred.getTeam());
        assertNull(transferred.getDerivation());
        TeamResponse oldTeam = teamService.listByDerivation(entityA.headUserId(), derivation.id())
                .stream().filter(item -> item.id().equals(team.id())).findFirst().orElseThrow();
        assertNull(oldTeam.leaderId());

        List<StatusHistory> afterTransfer = statusHistoryRepository
                .findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(occurrence.getOccurrenceId());
        assertEquals(1, afterTransfer.size());
        assertEquals(leader.getUserId(), afterTransfer.get(0).getChangedBy().getUserId());
        assertTrue(assignmentRepository.existsByRespondedBy_UserId(leader.getUserId()));
        assertTrue(teamAssignmentRepository.existsByAssignedBy_UserId(manager.getUserId()));

        assertThrows(ConflictException.class, () -> userService.deleteUser(adminId, leader.getUserId()));
    }

    @Test
    void roleNamesAreScopedAndSystemOrUsedRolesAreProtected() {
        Category category = createCategory("Energia");
        EntitySetup entity = createEntity("Entidade Roles", category.getCategoryId(),
                districtScope(geo.districtId()));

        createGlobalRole("Gestor", "VIEW_ALL_OCCURRENCES");
        assertThrows(ConflictException.class, () -> createGlobalRole("gestor", "VIEW_ALL_OCCURRENCES"));
        RoleResponse entityRole = createEntityRole(entity.id(), entity.headUserId(), "Gestor",
                "TRIAGE_OCCURRENCE");
        assertThrows(ConflictException.class, () -> roleService.createEntityRole(
                entity.headUserId(), entity.id(),
                new RoleRequest("GESTOR", "Duplicada", permissionIds("TRIAGE_OCCURRENCE"))));

        assertEquals(entity.id(), entityRole.entityId());
        assertThrows(ForbiddenException.class, () -> roleService.updateRole(adminId,
                entityRole.id(), new RoleRequest("Outro", null, null)));
        assertFalse(roleService.listRoles(entity.headUserId()).stream()
                .anyMatch(role -> role.entityId() != null && !role.entityId().equals(entity.id())));

        RoleResponse adminRole = roleRepository.findByNameIgnoreCaseAndResponsibleEntityIsNull("ADMIN")
                .map(RoleResponse::from).orElseThrow();
        assertThrows(ConflictException.class, () -> roleService.updateRole(adminId, adminRole.id(),
                new RoleRequest("ADMIN_ALTERADO", "Não permitido", null)));
        assertThrows(ConflictException.class, () -> roleService.deleteRole(adminId, adminRole.id()));
        assertThrows(ForbiddenException.class, () -> roleService.updateRole(
                entity.headUserId(), adminRole.id(), new RoleRequest("Outro", null, null)));

        createEntityUser(entity.headUserId(), entity.id(), "UtilizadorRole", entityRole.id(), null, null);
        assertThrows(ConflictException.class, () -> roleService.deleteRole(
                entity.headUserId(), entityRole.id()));
    }

    @Test
    void citizenRegistrationAlwaysUsesGlobalCitizenRole() {
        Category category = createCategory("Saúde");
        EntitySetup entity = createEntity("Entidade Cidadão", category.getCategoryId(),
                districtScope(geo.districtId()));
        createEntityRole(entity.id(), entity.headUserId(), "CIDADAO",
                "RESPOND_ASSIGNED_OCCURRENCE");

        User citizen = userService.registerCitizen(new RegisterRequest(
                "Cidadão", "Global", "cidadao.global@teste.mz", "840000000", "Password1"));
        RoleResponse globalCitizenRole = roleRepository
                .findByNameIgnoreCaseAndResponsibleEntityIsNull("CIDADAO")
                .map(RoleResponse::from)
                .orElseThrow();

        assertEquals(globalCitizenRole.id(), citizen.getRole().getRoleId());
        assertNull(citizen.getRole().getResponsibleEntity());
        assertNull(citizen.getResponsibleEntity());
        assertNull(citizen.getDerivation());
        assertNull(citizen.getTeam());
    }

}
