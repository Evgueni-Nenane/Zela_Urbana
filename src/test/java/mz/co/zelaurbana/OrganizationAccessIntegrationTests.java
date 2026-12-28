package mz.co.zelaurbana;

import java.util.List;

import org.junit.jupiter.api.Test;

import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.DerivationScopeBatchResponse;
import mz.co.zelaurbana.dto.EntityScopeBatchResponse;
import mz.co.zelaurbana.dto.PermissionResponse;
import mz.co.zelaurbana.dto.RegisterRequest;
import mz.co.zelaurbana.dto.ResponsibleEntityResponse;
import mz.co.zelaurbana.dto.RoleRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.dto.ScopeBatchRequest;
import mz.co.zelaurbana.dto.ScopeConflict;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.ScopeResponse;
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
    void entityScopesBatchIsAtomicAndReturnsConflicts() {
        Category category = createCategory("Âmbitos em lote");
        EntitySetup entity = createEntity("Entidade Lote", category.getCategoryId(),
                districtScope(geo.districtId()));
        ScopeRequest infulene = postScope(geo.infulenePostId());
        ScopeRequest machava = postScope(geo.machavaPostId());

        EntityScopeBatchResponse withConflicts = responsibleEntityService.addScopes(adminId,
                entity.id(), new ScopeBatchRequest(List.of(
                        infulene,
                        machava,
                        infulene,
                        districtScope(geo.districtId()))));
        assertEquals(0, withConflicts.added());
        assertEquals(2, withConflicts.conflicts().size());
        assertEquals(2, withConflicts.conflicts().get(0).index());
        assertEquals("DUPLICATE_IN_BATCH", withConflicts.conflicts().get(0).code());
        assertEquals(3, withConflicts.conflicts().get(1).index());
        assertEquals("ALREADY_EXISTS", withConflicts.conflicts().get(1).code());
        assertEquals(1, withConflicts.entity().scopes().size());

        EntityScopeBatchResponse applied = responsibleEntityService.addScopes(adminId,
                entity.id(), new ScopeBatchRequest(List.of(infulene, machava)));
        assertEquals(2, applied.added());
        assertTrue(applied.conflicts().isEmpty());
        assertEquals(3, applied.entity().scopes().size());

        EntityScopeBatchResponse secondAttempt = responsibleEntityService.addScopes(adminId,
                entity.id(), new ScopeBatchRequest(List.of(
                        neighborhoodScope(geo.bunhicaNeighborhoodId()), machava)));
        assertEquals(0, secondAttempt.added());
        assertEquals(1, secondAttempt.conflicts().size());
        assertEquals("ALREADY_EXISTS", secondAttempt.conflicts().get(0).code());
        assertEquals(3, secondAttempt.entity().scopes().size());
    }

    @Test
    void derivationScopesBatchIsAtomicAndReturnsConflicts() {
        Category category = createCategory("Derivações em lote");
        EntitySetup entity = createEntity("Entidade Lote Derivações", category.getCategoryId(),
                districtScope(geo.districtId()));
        ScopeRequest machava = postScope(geo.machavaPostId());
        ScopeRequest infulene = postScope(geo.infulenePostId());
        DerivationResponse first = createDerivation(entity.id(), entity.headUserId(), "Primeira");
        derivationService.addScope(entity.headUserId(), first.id(), infulene);
        DerivationResponse second = createDerivation(entity.id(), entity.headUserId(), "Segunda");
        DerivationScopeBatchResponse withConflicts = derivationService.addScopes(
                entity.headUserId(), second.id(), new ScopeBatchRequest(List.of(
                        infulene,
                        machava,
                        machava,
                        neighborhoodScope(geo.bunhicaNeighborhoodId()),
                        districtScope(geo.otherDistrictId()))));
        assertEquals(0, withConflicts.added());
        assertEquals(3, withConflicts.conflicts().size());
        List<ScopeConflict> conflicts = withConflicts.conflicts();
        assertEquals(0, conflicts.get(0).index());
        assertEquals("SIBLING_DERIVATION", conflicts.get(0).code());
        assertEquals(2, conflicts.get(1).index());
        assertEquals("DUPLICATE_IN_BATCH", conflicts.get(1).code());
        assertEquals(4, conflicts.get(2).index());
        assertEquals("OUTSIDE_ENTITY_SCOPE", conflicts.get(2).code());
        assertTrue(conflicts.get(0).msg().contains("derivação"));

        DerivationScopeBatchResponse applied = derivationService.addScopes(
                entity.headUserId(), second.id(), new ScopeBatchRequest(List.of(
                        machava,
                        neighborhoodScope(geo.bunhicaNeighborhoodId()))));
        assertEquals(2, applied.added());
        assertTrue(applied.conflicts().isEmpty());
        assertEquals(2, applied.derivation().scopes().size());

        DerivationScopeBatchResponse repeated = derivationService.addScopes(
                entity.headUserId(), second.id(), new ScopeBatchRequest(List.of(
                        machava,
                        infulene)));
        assertEquals(0, repeated.added());
        assertEquals(2, repeated.conflicts().size());
        assertEquals("ALREADY_EXISTS", repeated.conflicts().get(0).code());
        assertEquals("SIBLING_DERIVATION", repeated.conflicts().get(1).code());
        assertEquals(2, repeated.derivation().scopes().size());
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
        assertTrue(headPermissions.stream().anyMatch(item -> item.name().equals("FORWARD_OCCURRENCE")));
        assertFalse(headPermissions.stream().anyMatch(item -> item.name().equals("TRIAGE_OCCURRENCE")));
        assertFalse(headPermissions.stream().anyMatch(item -> item.name().equals("VIEW_TEAM_OCCURRENCES")));
        assertFalse(headPermissions.stream().anyMatch(item -> item.name().equals("MANAGE_USERS")));

        List<PermissionResponse> adminPermissions = roleService.listPermissions(adminId);
        assertEquals(11, adminPermissions.size());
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
                roleA.id(), null);
        assertEquals(entityA.id(), userA.getResponsibleEntity().getResponsibleId());
        assertEquals(roleA.id(), userA.getRole().getRoleId());

        RoleResponse globalRole = createGlobalRole("LIVRE_1",
                "VIEW_ALL_OCCURRENCES");
        assertThrows(ForbiddenException.class, () -> userService.createUser(
                entityA.headUserId(), new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Nome", "Global", "global@teste.mz", "840000000", "Password1",
                        globalRole.id(), null, null, true)));
        assertThrows(BadRequestException.class, () -> userService.createUser(
                entityA.headUserId(), new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Nome", "Outra", "outra@teste.mz", "840000000", "Password1",
                        roleB.id(), null, null, true)));

        User userB = createEntityUser(entityB.headUserId(), entityB.id(), "UtilizadorB",
                roleB.id(), null);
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
    void userOrganizationRespectsDerivationAndEntityRules() {
        Category category = createCategory("Vias");
        EntitySetup entityA = createEntity("Entidade Organização", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup entityB = createEntity("Entidade Organização B", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));
        RoleResponse roleA = createEntityRole(entityA.id(), entityA.headUserId(), "Operacional",
                "RESPOND_ASSIGNED_OCCURRENCE");
        DerivationResponse derivation1 = createDerivation(entityA.id(), entityA.headUserId(), "D1");
        DerivationResponse derivation2 = createDerivation(entityA.id(), entityA.headUserId(), "D2");
        DerivationResponse derivationB = createDerivation(entityB.id(), entityB.headUserId(), "DB");

        User user = createEntityUser(entityA.headUserId(), entityA.id(), "Operacional",
                roleA.id(), null);

        User placed = userService.updateOrganization(entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(derivation1.id()));
        assertEquals(derivation1.id(), placed.getDerivation().getDerivationId());

        User moved = userService.updateOrganization(entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(derivation2.id()));
        assertEquals(derivation2.id(), moved.getDerivation().getDerivationId());

        assertThrows(BadRequestException.class, () -> userService.updateOrganization(
                entityA.headUserId(), user.getUserId(),
                new UserOrganizationRequest(derivationB.id())));
        assertThrows(BadRequestException.class, () -> userService.createUser(
                entityA.headUserId(), new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Nome", "Derivação Alheia", "derivacao.alheia@teste.mz",
                        "840000000", "Password1", roleA.id(), entityA.id(),
                        derivationB.id(), true)));

        User citizen = userService.registerCitizen(new RegisterRequest(
                "Cidadão", "Sem Entidade", "cidadao.org@teste.mz", "840000000", "Password1"));
        assertNull(citizen.getResponsibleEntity());
        assertThrows(BadRequestException.class, () -> userService.updateOrganization(
                adminId, citizen.getUserId(), new UserOrganizationRequest(derivation1.id())));
        assertThrows(BadRequestException.class, () -> userService.createUser(adminId,
                new mz.co.zelaurbana.dto.CreateUserRequest(
                        "Sem", "Entidade", "sem.entidade@teste.mz", "840000000", "Password1",
                        createGlobalRole("GLOBAL_SEM_ENTIDADE").id(), null, derivation1.id(), true)));

        User headPlaced = userService.updateOrganization(entityA.headUserId(), entityA.headUserId(),
                new UserOrganizationRequest(derivation1.id()));
        assertEquals(derivation1.id(), headPlaced.getDerivation().getDerivationId());
    }

    @Test
    void userTransferPreservesHistoryAndClearsDerivation() {
        Category category = createCategory("Mobilidade");
        EntitySetup entityA = createEntity("Entidade Transferência A", category.getCategoryId(),
                districtScope(geo.districtId()));
        EntitySetup entityB = createEntity("Entidade Transferência B", category.getCategoryId(),
                districtScope(geo.otherDistrictId()));

        DerivationResponse derivation = createDerivation(entityA.id(), entityA.headUserId(), "D");
        derivationService.addScope(entityA.headUserId(), derivation.id(),
                districtScope(geo.districtId()));

        RoleResponse operatorRole = createEntityRole(entityA.id(), entityA.headUserId(), "Operacional",
                "RESPOND_ASSIGNED_OCCURRENCE", "VIEW_DERIVATION_OCCURRENCES",
                "UPDATE_OCCURRENCE_STATUS");
        RoleResponse roleB = createEntityRole(entityB.id(), entityB.headUserId(), "Operacional B",
                "RESPOND_ASSIGNED_OCCURRENCE");

        User operator = createEntityUser(entityA.headUserId(), entityA.id(), "Operador",
                operatorRole.id(), derivation.id());

        Occurrence occurrence = createOccurrenceAt(category, false);
        assertEquals(entityA.id(), occurrence.getResponsibleEntity().getResponsibleId());
        assignmentService.respond(operator.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.RespondAssignmentRequest(true, null, null));
        assignmentService.updateStatus(operator.getUserId(), occurrence.getOccurrenceId(),
                new mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest(
                        OccurrenceStatus.IN_PROGRESS, "Em acompanhamento"));

        List<StatusHistory> beforeTransfer = statusHistoryRepository
                .findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(occurrence.getOccurrenceId());
        assertEquals(1, beforeTransfer.size());
        assertEquals(operator.getUserId(), beforeTransfer.get(0).getChangedBy().getUserId());

        User transferred = userService.updateUser(adminId, operator.getUserId(),
                new UpdateUserRequest(null, null, null, null,
                        roleB.id(), entityB.id(), null));
        assertEquals(entityB.id(), transferred.getResponsibleEntity().getResponsibleId());
        assertEquals(roleB.id(), transferred.getRole().getRoleId());
        assertNull(transferred.getDerivation());

        List<StatusHistory> afterTransfer = statusHistoryRepository
                .findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(occurrence.getOccurrenceId());
        assertEquals(1, afterTransfer.size());
        assertEquals(operator.getUserId(), afterTransfer.get(0).getChangedBy().getUserId());
        assertTrue(assignmentRepository.existsByRespondedBy_UserId(operator.getUserId()));
        assertTrue(statusHistoryRepository.existsByChangedBy_UserId(operator.getUserId()));

        assertThrows(ConflictException.class, () -> userService.deleteUser(adminId, operator.getUserId()));
    }

    @Test
    void roleNamesAreScopedAndSystemOrUsedRolesAreProtected() {
        Category category = createCategory("Energia");
        EntitySetup entity = createEntity("Entidade Roles", category.getCategoryId(),
                districtScope(geo.districtId()));

        createGlobalRole("Gestor", "VIEW_ALL_OCCURRENCES");
        assertThrows(ConflictException.class, () -> createGlobalRole("gestor", "VIEW_ALL_OCCURRENCES"));
        RoleResponse entityRole = createEntityRole(entity.id(), entity.headUserId(), "Gestor",
                "FORWARD_OCCURRENCE");
        assertThrows(ConflictException.class, () -> roleService.createEntityRole(
                entity.headUserId(), entity.id(),
                new RoleRequest("GESTOR", "Duplicada", permissionIds("FORWARD_OCCURRENCE"))));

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

        createEntityUser(entity.headUserId(), entity.id(), "UtilizadorRole", entityRole.id(), null);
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
    }

}
