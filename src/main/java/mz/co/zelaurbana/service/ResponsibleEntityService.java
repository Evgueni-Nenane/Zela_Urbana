package mz.co.zelaurbana.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.CreateResponsibleEntityRequest;
import mz.co.zelaurbana.dto.EntityScopeBatchResponse;
import mz.co.zelaurbana.dto.ResponsibleEntityResponse;
import mz.co.zelaurbana.dto.ScopeBatchRequest;
import mz.co.zelaurbana.dto.ScopeConflict;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.ScopeResponse;
import mz.co.zelaurbana.dto.UpdateResponsibleEntityRequest;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.DerivationScope;
import mz.co.zelaurbana.entity.EntityScope;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.CategoryRepository;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.DerivationScopeRepository;
import mz.co.zelaurbana.repository.EntityScopeRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class ResponsibleEntityService {

    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final EntityScopeRepository entityScopeRepository;
    private final DerivationRepository derivationRepository;
    private final DerivationScopeRepository derivationScopeRepository;
    private final TerritoryService territoryService;
    private final AccessService accessService;
    private final AuditService auditService;

    public ResponsibleEntityService(ResponsibleEntityRepository responsibleEntityRepository,
            CategoryRepository categoryRepository,
            UserRepository userRepository,
            EntityScopeRepository entityScopeRepository,
            DerivationRepository derivationRepository,
            DerivationScopeRepository derivationScopeRepository,
            TerritoryService territoryService,
            AccessService accessService,
            AuditService auditService) {
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.entityScopeRepository = entityScopeRepository;
        this.derivationRepository = derivationRepository;
        this.derivationScopeRepository = derivationScopeRepository;
        this.territoryService = territoryService;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ResponsibleEntityResponse> getAll(Long actorId) {
        User actor = accessService.findActor(actorId);
        if (accessService.hasPermission(actor, Permissions.MANAGE_ENTITIES)) {
            return responsibleEntityRepository.findAll().stream()
                    .map(this::toResponse)
                    .toList();
        }
        ResponsibleEntity ownEntity = actor.getResponsibleEntity();
        if (ownEntity == null) {
            throw new ForbiddenException("Sem permissão para consultar entidades responsáveis");
        }
        return List.of(toResponse(findEntity(ownEntity.getResponsibleId())));
    }

    @Transactional(readOnly = true)
    public ResponsibleEntityResponse getById(Long actorId, Long entityId) {
        User actor = accessService.findActor(actorId);
        if (!accessService.hasPermission(actor, Permissions.MANAGE_ENTITIES)
                && !accessService.belongsToEntity(actor, entityId)) {
            throw new ForbiddenException("Sem permissão para consultar esta entidade responsável");
        }
        return toResponse(findEntity(entityId));
    }

    @Transactional
    public ResponsibleEntityResponse create(Long actorId, CreateResponsibleEntityRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_ENTITIES);
        if (request == null) {
            throw new BadRequestException("Dados da entidade responsável são obrigatórios");
        }

        String name = requiredText(request.name(), "name", 150);
        String contact = requiredText(request.contact(), "contact", 10);
        String email = requiredText(request.email(), "email", 100);
        Set<Category> categories = resolveCategories(request.categoryIds());

        if (request.headUserId() == null) {
            throw new BadRequestException("O chefe da entidade é obrigatório");
        }
        User headUser = userRepository.findById(request.headUserId())
                .orElseThrow(() -> new BadRequestException(
                        "Utilizador chefe não encontrado: " + request.headUserId()));
        if (responsibleEntityRepository.existsByHeadUser_UserId(headUser.getUserId())) {
            throw new ConflictException("O utilizador já é chefe de outra entidade");
        }
        if (headUser.getResponsibleEntity() != null) {
            throw new ConflictException("O utilizador chefe já pertence a outra entidade");
        }
        if (headUser.getRole() == null || headUser.getRole().isSystemRole()) {
            throw new BadRequestException(
                    "O chefe da entidade não pode ter uma role de sistema");
        }

        ResponsibleEntity entity = new ResponsibleEntity();
        entity.setName(name);
        entity.setContact(contact);
        entity.setEmail(email);
        entity.setHeadUser(headUser);
        entity.setCategories(categories);
        entity = responsibleEntityRepository.save(entity);

        headUser.setResponsibleEntity(entity);
        userRepository.save(headUser);

        auditService.record(actor, AuditAction.ENTITY_CREATED,
                "ResponsibleEntity: " + entity.getResponsibleId(),
                "Criada entidade responsável " + entity.getName());
        return toResponse(entity);
    }

    @Transactional
    public ResponsibleEntityResponse update(Long actorId, Long entityId, UpdateResponsibleEntityRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_ENTITIES);
        if (request == null) {
            throw new BadRequestException("Dados da entidade responsável são obrigatórios");
        }
        ResponsibleEntity entity = findEntity(entityId);
        if (request.name() != null) {
            entity.setName(requiredText(request.name(), "name", 150));
        }
        if (request.contact() != null) {
            entity.setContact(requiredText(request.contact(), "contact", 10));
        }
        if (request.email() != null) {
            entity.setEmail(requiredText(request.email(), "email", 100));
        }
        if (request.categoryIds() != null) {
            entity.setCategories(resolveCategories(request.categoryIds()));
        }
        ResponsibleEntity saved = responsibleEntityRepository.save(entity);
        auditService.record(actor, AuditAction.ENTITY_UPDATED,
                "ResponsibleEntity: " + saved.getResponsibleId(),
                "Actualizada entidade responsável " + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public ResponsibleEntityResponse addScope(Long actorId, Long entityId, ScopeRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_ENTITIES);
        ResponsibleEntity entity = findEntity(entityId);
        TerritoryService.ResolvedTerritory territory = territoryService.resolve(request);
        List<EntityScope> existing = entityScopeRepository.findByResponsibleEntity_ResponsibleId(entityId);
        for (EntityScope scope : existing) {
            if (territoryService.sameTerritory(territoryService.resolve(scope), territory)) {
                throw new ConflictException("A entidade já possui este âmbito territorial");
            }
        }
        EntityScope scope = new EntityScope();
        scope.setResponsibleEntity(entity);
        territoryService.apply(scope, territory);
        entityScopeRepository.save(scope);
        auditService.record(actor, AuditAction.ENTITY_SCOPE_ADDED,
                "ResponsibleEntity: " + entityId,
                "Adicionado âmbito territorial à entidade " + entity.getName());
        return toResponse(entity);
    }

    @Transactional
    public EntityScopeBatchResponse addScopes(Long actorId, Long entityId, ScopeBatchRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_ENTITIES);
        ResponsibleEntity entity = findEntity(entityId);
        if (request == null || request.scopes() == null || request.scopes().isEmpty()) {
            throw new BadRequestException("Indique pelo menos um âmbito territorial");
        }
        if (request.scopes().size() > 500) {
            throw new BadRequestException("O pedido não pode ter mais de 500 âmbitos");
        }

        List<TerritoryService.ResolvedTerritory> existing = entityScopeRepository
                .findByResponsibleEntity_ResponsibleId(entityId).stream()
                .map(territoryService::resolve)
                .toList();
        List<TerritoryService.ResolvedTerritory> seen = new ArrayList<>();
        List<TerritoryService.ResolvedTerritory> toAdd = new ArrayList<>();
        List<ScopeConflict> conflicts = new ArrayList<>();
        List<ScopeRequest> items = request.scopes();
        for (int index = 0; index < items.size(); index++) {
            ScopeRequest item = items.get(index);
            TerritoryService.ResolvedTerritory territory = territoryService.resolve(item);
            boolean duplicateInBatch = seen.stream()
                    .anyMatch(previous -> territoryService.sameTerritory(previous, territory));
            boolean alreadyExists = existing.stream()
                    .anyMatch(current -> territoryService.sameTerritory(current, territory));
            seen.add(territory);
            if (alreadyExists) {
                conflicts.add(new ScopeConflict(index, "ALREADY_EXISTS",
                        "A entidade já possui este âmbito territorial", item));
            } else if (duplicateInBatch) {
                conflicts.add(new ScopeConflict(index, "DUPLICATE_IN_BATCH",
                        "O pedido contém âmbitos territoriais repetidos", item));
            } else {
                toAdd.add(territory);
            }
        }
        if (!conflicts.isEmpty()) {
            return new EntityScopeBatchResponse(toResponse(entity), 0, conflicts);
        }

        List<EntityScope> scopes = new ArrayList<>();
        for (TerritoryService.ResolvedTerritory territory : toAdd) {
            EntityScope scope = new EntityScope();
            scope.setResponsibleEntity(entity);
            territoryService.apply(scope, territory);
            scopes.add(scope);
        }
        entityScopeRepository.saveAll(scopes);
        if (!scopes.isEmpty()) {
            auditService.record(actor, AuditAction.ENTITY_SCOPE_ADDED,
                    "ResponsibleEntity: " + entityId,
                    "Adicionados " + scopes.size() + " âmbitos territoriais à entidade "
                            + entity.getName());
        }
        return new EntityScopeBatchResponse(toResponse(entity), scopes.size(), List.of());
    }

    @Transactional
    public ResponsibleEntityResponse removeScope(Long actorId, Long entityId, Long scopeId) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_ENTITIES);
        ResponsibleEntity entity = findEntity(entityId);
        EntityScope scope = entityScopeRepository.findById(scopeId)
                .orElseThrow(() -> new ResourceNotFoundException("Âmbito da entidade não encontrado: " + scopeId));
        if (!scope.getResponsibleEntity().getResponsibleId().equals(entityId)) {
            throw new BadRequestException("O âmbito não pertence à entidade indicada");
        }

        List<EntityScope> remaining = entityScopeRepository.findByResponsibleEntity_ResponsibleId(entityId).stream()
                .filter(item -> !item.getEntityScopeId().equals(scopeId))
                .toList();
        for (Derivation derivation : derivationRepository.findByResponsibleEntity_ResponsibleId(entityId)) {
            for (DerivationScope derivationScope : derivationScopeRepository
                    .findByDerivation_DerivationId(derivation.getDerivationId())) {
                TerritoryService.ResolvedTerritory territory = territoryService.resolve(derivationScope);
                boolean stillCovered = remaining.stream()
                        .map(territoryService::resolve)
                        .anyMatch(entityTerritory -> territoryService.isWithin(territory, entityTerritory));
                if (!stillCovered) {
                    throw new ConflictException(
                            "Existem derivações com âmbito territorial fora do âmbito da entidade");
                }
            }
        }

        entityScopeRepository.delete(scope);
        auditService.record(actor, AuditAction.ENTITY_SCOPE_REMOVED,
                "ResponsibleEntity: " + entityId,
                "Removido âmbito territorial da entidade " + entity.getName());
        return toResponse(entity);
    }

    ResponsibleEntity findEntity(Long entityId) {
        return responsibleEntityRepository.findById(entityId)
                .orElseThrow(() -> new ResourceNotFoundException("Entidade responsável não encontrada: " + entityId));
    }

    public ResponsibleEntityResponse toResponse(ResponsibleEntity entity) {
        List<ScopeResponse> scopes = entityScopeRepository
                .findByResponsibleEntity_ResponsibleId(entity.getResponsibleId()).stream()
                .map(territoryService::toResponse)
                .toList();
        return ResponsibleEntityResponse.from(entity, scopes);
    }

    private Set<Category> resolveCategories(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            throw new BadRequestException("Seleccione pelo menos uma categoria de actuação");
        }
        Set<Long> ids = new HashSet<>(categoryIds);
        List<Category> categories = categoryRepository.findAllById(ids);
        if (categories.size() != ids.size()) {
            throw new BadRequestException("Existem categorias inexistentes no pedido");
        }
        return new HashSet<>(categories);
    }

    private static String requiredText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("O campo '" + field + "' é obrigatório");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo '" + field + "' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }
}
