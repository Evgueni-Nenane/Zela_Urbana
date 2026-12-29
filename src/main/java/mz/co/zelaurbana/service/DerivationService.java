package mz.co.zelaurbana.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.DerivationRequest;
import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.DerivationScopeBatchResponse;
import mz.co.zelaurbana.dto.ScopeBatchRequest;
import mz.co.zelaurbana.dto.ScopeConflict;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.ScopeResponse;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.DerivationScope;
import mz.co.zelaurbana.entity.EntityScope;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ConflictException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.DerivationScopeRepository;
import mz.co.zelaurbana.repository.EntityScopeRepository;
import mz.co.zelaurbana.repository.OccurrenceAssignmentRepository;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import mz.co.zelaurbana.repository.OccurrenceReferralRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class DerivationService {

    private final DerivationRepository derivationRepository;
    private final DerivationScopeRepository derivationScopeRepository;
    private final EntityScopeRepository entityScopeRepository;
    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final OccurrenceReferralRepository occurrenceReferralRepository;
    private final OccurrenceAssignmentRepository occurrenceAssignmentRepository;
    private final UserRepository userRepository;
    private final OccurrenceRepository occurrenceRepository;
    private final TerritoryService territoryService;
    private final AccessService accessService;
    private final AuditService auditService;

    public DerivationService(DerivationRepository derivationRepository,
            DerivationScopeRepository derivationScopeRepository,
            EntityScopeRepository entityScopeRepository,
            ResponsibleEntityRepository responsibleEntityRepository,
            OccurrenceReferralRepository occurrenceReferralRepository,
            OccurrenceAssignmentRepository occurrenceAssignmentRepository,
            UserRepository userRepository,
            OccurrenceRepository occurrenceRepository,
            TerritoryService territoryService,
            AccessService accessService,
            AuditService auditService) {
        this.derivationRepository = derivationRepository;
        this.derivationScopeRepository = derivationScopeRepository;
        this.entityScopeRepository = entityScopeRepository;
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.occurrenceReferralRepository = occurrenceReferralRepository;
        this.occurrenceAssignmentRepository = occurrenceAssignmentRepository;
        this.userRepository = userRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.territoryService = territoryService;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DerivationResponse> listByEntity(Long actorId, Long entityId) {
        User actor = accessService.findActor(actorId);
        ResponsibleEntity entity = findEntity(entityId);
        boolean canSee = accessService.hasPermission(actor, Permissions.MANAGE_ENTITIES)
                || accessService.isEntityHead(actor, entity)
                || (actor.getResponsibleEntity() != null
                        && actor.getResponsibleEntity().getResponsibleId().equals(entityId));
        if (!canSee) {
            throw new ForbiddenException("Sem permissão para consultar a estrutura desta entidade");
        }
        return derivationRepository.findByResponsibleEntity_ResponsibleId(entityId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DerivationResponse create(Long actorId, Long entityId, DerivationRequest request) {
        User actor = accessService.findActor(actorId);
        ResponsibleEntity entity = findEntity(entityId);
        accessService.requireEntityHead(actor, entity);
        if (request == null) {
            throw new BadRequestException("Dados da derivação são obrigatórios");
        }

        Derivation derivation = new Derivation();
        derivation.setResponsibleEntity(entity);
        derivation.setName(requiredText(request.name(), "name", 150));
        derivation.setDescription(optionalText(request.description(), 255));
        derivation.setContact(optionalText(request.contact(), 255));
        derivation.setActive(request.active() == null || request.active());
        if (request.parentDerivationId() != null) {
            Derivation parent = findDerivation(request.parentDerivationId());
            if (!parent.getResponsibleEntity().getResponsibleId().equals(entityId)) {
                throw new BadRequestException("A derivação superior deve pertencer à mesma entidade");
            }
            derivation.setParentDerivation(parent);
        }
        Derivation saved = derivationRepository.save(derivation);
        auditService.record(actor, AuditAction.DERIVATION_CREATED,
                "Derivation: " + saved.getDerivationId(),
                "Criada derivação " + saved.getName() + " em " + entity.getName());
        return toResponse(saved);
    }

    @Transactional
    public DerivationResponse update(Long actorId, Long derivationId, DerivationRequest request) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        accessService.requireEntityHead(actor, derivation.getResponsibleEntity());
        if (request == null) {
            throw new BadRequestException("Dados da derivação são obrigatórios");
        }
        if (request.name() != null) {
            derivation.setName(requiredText(request.name(), "name", 150));
        }
        if (request.description() != null) {
            derivation.setDescription(optionalText(request.description(), 255));
        }
        if (request.contact() != null) {
            derivation.setContact(optionalText(request.contact(), 255));
        }
        if (request.active() != null) {
            derivation.setActive(request.active());
        }
        if (request.parentDerivationId() != null) {
            Derivation parent = findDerivation(request.parentDerivationId());
            if (!parent.getResponsibleEntity().getResponsibleId()
                    .equals(derivation.getResponsibleEntity().getResponsibleId())) {
                throw new BadRequestException("A derivação superior deve pertencer à mesma entidade");
            }
            ensureNoCycle(derivation, parent);
            derivation.setParentDerivation(parent);
        }
        Derivation saved = derivationRepository.save(derivation);
        auditService.record(actor, AuditAction.DERIVATION_UPDATED,
                "Derivation: " + saved.getDerivationId(),
                "Actualizada derivação " + saved.getName());
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long actorId, Long derivationId) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        accessService.requireEntityHead(actor, derivation.getResponsibleEntity());
        if (derivationRepository.existsByParentDerivation_DerivationId(derivationId)) {
            throw new ConflictException("A derivação possui sub-derivações");
        }
        if (occurrenceReferralRepository.existsByFromDerivation_DerivationId(derivationId)
                || occurrenceReferralRepository.existsByToDerivation_DerivationId(derivationId)
                || occurrenceAssignmentRepository.existsByRequestedDerivation_DerivationId(derivationId)) {
            throw new ConflictException("A derivação possui histórico de reencaminhamentos");
        }
        if (userRepository.existsByDerivation_DerivationId(derivationId)) {
            throw new ConflictException("A derivação possui utilizadores associados");
        }
        if (occurrenceRepository.existsByDerivation_DerivationId(derivationId)) {
            throw new ConflictException("A derivação possui ocorrências encaminhadas");
        }
        derivationScopeRepository.deleteAll(
                derivationScopeRepository.findByDerivation_DerivationId(derivationId));
        derivationRepository.delete(derivation);
        auditService.record(actor, AuditAction.DERIVATION_DELETED,
                "Derivation: " + derivationId,
                "Removida derivação " + derivation.getName());
    }

    @Transactional
    public DerivationResponse addScope(Long actorId, Long derivationId, ScopeRequest request) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        ResponsibleEntity entity = derivation.getResponsibleEntity();
        accessService.requireEntityHead(actor, entity);

        TerritoryService.ResolvedTerritory territory = territoryService.resolve(request);
        List<EntityScope> entityScopes = entityScopeRepository
                .findByResponsibleEntity_ResponsibleId(entity.getResponsibleId());
        boolean insideEntity = entityScopes.stream()
                .map(territoryService::resolve)
                .anyMatch(entityTerritory -> territoryService.isWithin(territory, entityTerritory));
        if (!insideEntity) {
            throw new BadRequestException(
                    "O âmbito da derivação tem de pertencer ao âmbito territorial da entidade");
        }

        List<DerivationScope> ownScopes = derivationScopeRepository
                .findByDerivation_DerivationId(derivationId);
        for (DerivationScope existing : ownScopes) {
            if (territoryService.sameTerritory(territoryService.resolve(existing), territory)) {
                throw new ConflictException("A derivação já possui este âmbito territorial");
            }
        }

        for (Derivation sibling : derivationRepository.findByResponsibleEntity_ResponsibleId(
                entity.getResponsibleId())) {
            if (sibling.getDerivationId().equals(derivationId)) {
                continue;
            }
            for (DerivationScope siblingScope : derivationScopeRepository
                    .findByDerivation_DerivationId(sibling.getDerivationId())) {
                if (territoryService.sameTerritory(territoryService.resolve(siblingScope), territory)) {
                    throw new ConflictException(
                            "Já existe outra derivação da entidade com o mesmo território");
                }
            }
        }

        DerivationScope scope = new DerivationScope();
        scope.setDerivation(derivation);
        territoryService.apply(scope, territory);
        derivationScopeRepository.save(scope);
        auditService.record(actor, AuditAction.DERIVATION_SCOPE_ADDED,
                "Derivation: " + derivationId,
                "Adicionado âmbito territorial à derivação " + derivation.getName());
        return toResponse(derivation);
    }

    @Transactional
    public DerivationScopeBatchResponse addScopes(Long actorId, Long derivationId,
            ScopeBatchRequest request) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        ResponsibleEntity entity = derivation.getResponsibleEntity();
        accessService.requireEntityHead(actor, entity);
        if (request == null || request.scopes() == null || request.scopes().isEmpty()) {
            throw new BadRequestException("Indique pelo menos um âmbito territorial");
        }
        if (request.scopes().size() > 500) {
            throw new BadRequestException("O pedido não pode ter mais de 500 âmbitos");
        }

        List<TerritoryService.ResolvedTerritory> entityTerritories = entityScopeRepository
                .findByResponsibleEntity_ResponsibleId(entity.getResponsibleId()).stream()
                .map(territoryService::resolve)
                .toList();
        List<TerritoryService.ResolvedTerritory> ownTerritories = derivationScopeRepository
                .findByDerivation_DerivationId(derivationId).stream()
                .map(territoryService::resolve)
                .toList();
        List<Long> siblingIds = derivationRepository
                .findByResponsibleEntity_ResponsibleId(entity.getResponsibleId()).stream()
                .filter(sibling -> !sibling.getDerivationId().equals(derivationId))
                .map(Derivation::getDerivationId)
                .toList();
        List<TerritoryService.ResolvedTerritory> siblingTerritories = siblingIds.isEmpty()
                ? List.of()
                : derivationScopeRepository.findByDerivation_DerivationIdIn(siblingIds).stream()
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
            boolean insideEntity = entityTerritories.stream()
                    .anyMatch(entityTerritory -> territoryService.isWithin(territory, entityTerritory));
            boolean alreadyExists = ownTerritories.stream()
                    .anyMatch(current -> territoryService.sameTerritory(current, territory));
            boolean siblingConflict = siblingTerritories.stream()
                    .anyMatch(current -> territoryService.sameTerritory(current, territory));
            seen.add(territory);
            if (!insideEntity) {
                conflicts.add(new ScopeConflict(index, "OUTSIDE_ENTITY_SCOPE",
                        "O âmbito da derivação tem de pertencer ao âmbito territorial da entidade",
                        item));
            } else if (alreadyExists) {
                conflicts.add(new ScopeConflict(index, "ALREADY_EXISTS",
                        "A derivação já possui este âmbito territorial", item));
            } else if (duplicateInBatch) {
                conflicts.add(new ScopeConflict(index, "DUPLICATE_IN_BATCH",
                        "O pedido contém âmbitos territoriais repetidos", item));
            } else if (siblingConflict) {
                conflicts.add(new ScopeConflict(index, "SIBLING_DERIVATION",
                        "Já existe outra derivação da entidade com o mesmo território", item));
            } else {
                toAdd.add(territory);
            }
        }
        if (!conflicts.isEmpty()) {
            return new DerivationScopeBatchResponse(toResponse(derivation), 0, conflicts);
        }

        List<DerivationScope> scopes = new ArrayList<>();
        for (TerritoryService.ResolvedTerritory territory : toAdd) {
            DerivationScope scope = new DerivationScope();
            scope.setDerivation(derivation);
            territoryService.apply(scope, territory);
            scopes.add(scope);
        }
        derivationScopeRepository.saveAll(scopes);
        if (!scopes.isEmpty()) {
            auditService.record(actor, AuditAction.DERIVATION_SCOPE_ADDED,
                    "Derivation: " + derivationId,
                    "Adicionados " + scopes.size() + " âmbitos territoriais à derivação "
                            + derivation.getName());
        }
        return new DerivationScopeBatchResponse(toResponse(derivation), scopes.size(), List.of());
    }

    @Transactional
    public DerivationResponse removeScope(Long actorId, Long derivationId, Long scopeId) {
        User actor = accessService.findActor(actorId);
        Derivation derivation = findDerivation(derivationId);
        accessService.requireEntityHead(actor, derivation.getResponsibleEntity());
        DerivationScope scope = derivationScopeRepository.findById(scopeId)
                .orElseThrow(() -> new ResourceNotFoundException("Âmbito da derivação não encontrado: " + scopeId));
        if (!scope.getDerivation().getDerivationId().equals(derivationId)) {
            throw new BadRequestException("O âmbito não pertence à derivação indicada");
        }
        derivationScopeRepository.delete(scope);
        auditService.record(actor, AuditAction.DERIVATION_SCOPE_REMOVED,
                "Derivation: " + derivationId,
                "Removido âmbito territorial da derivação " + derivation.getName());
        return toResponse(derivation);
    }

    private void ensureNoCycle(Derivation derivation, Derivation newParent) {
        Derivation current = newParent;
        while (current != null) {
            if (current.getDerivationId().equals(derivation.getDerivationId())) {
                throw new BadRequestException("A hierarquia de derivações não pode conter ciclos");
            }
            current = current.getParentDerivation();
        }
    }

    private DerivationResponse toResponse(Derivation derivation) {
        List<ScopeResponse> scopes = derivationScopeRepository
                .findByDerivation_DerivationId(derivation.getDerivationId()).stream()
                .map(territoryService::toResponse)
                .toList();
        return DerivationResponse.from(derivation, scopes);
    }

    Derivation findDerivation(Long derivationId) {
        return derivationRepository.findById(derivationId)
                .orElseThrow(() -> new ResourceNotFoundException("Derivação não encontrada: " + derivationId));
    }

    private ResponsibleEntity findEntity(Long entityId) {
        return responsibleEntityRepository.findById(entityId)
                .orElseThrow(() -> new ResourceNotFoundException("Entidade responsável não encontrada: " + entityId));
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

    private static String optionalText(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo 'description' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }
}
