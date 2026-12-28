package mz.co.zelaurbana.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import mz.co.zelaurbana.entity.AssignmentStatus;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Derivation;
import mz.co.zelaurbana.entity.DerivationScope;
import mz.co.zelaurbana.entity.EntityScope;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.RoutingIssue;
import mz.co.zelaurbana.repository.DerivationRepository;
import mz.co.zelaurbana.repository.DerivationScopeRepository;
import mz.co.zelaurbana.repository.EntityScopeRepository;
import mz.co.zelaurbana.repository.OccurrenceAssignmentRepository;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;

/**
 * Calcula elegibilidade de entidades e encaminhamento para derivações a partir
 * das categorias de actuação e dos âmbitos territoriais configurados.
 */
@Service
public class OccurrenceEligibilityService {

    private final ResponsibleEntityRepository responsibleEntityRepository;
    private final EntityScopeRepository entityScopeRepository;
    private final DerivationRepository derivationRepository;
    private final DerivationScopeRepository derivationScopeRepository;
    private final OccurrenceAssignmentRepository assignmentRepository;
    private final TerritoryService territoryService;

    public OccurrenceEligibilityService(ResponsibleEntityRepository responsibleEntityRepository,
            EntityScopeRepository entityScopeRepository,
            DerivationRepository derivationRepository,
            DerivationScopeRepository derivationScopeRepository,
            OccurrenceAssignmentRepository assignmentRepository,
            TerritoryService territoryService) {
        this.responsibleEntityRepository = responsibleEntityRepository;
        this.entityScopeRepository = entityScopeRepository;
        this.derivationRepository = derivationRepository;
        this.derivationScopeRepository = derivationScopeRepository;
        this.assignmentRepository = assignmentRepository;
        this.territoryService = territoryService;
    }

    public List<ResponsibleEntity> eligibleEntities(Occurrence occurrence) {
        return responsibleEntityRepository.findAll().stream()
                .filter(entity -> isEligible(entity, occurrence))
                .sorted(Comparator.comparing(ResponsibleEntity::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<ResponsibleEntity> eligibleEntitiesExcludingRefused(Occurrence occurrence) {
        Set<Long> refusedEntityIds = new HashSet<>();
        assignmentRepository.findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(occurrence.getOccurrenceId())
                .stream()
                .filter(assignment -> assignment.getStatus() == AssignmentStatus.REFUSED)
                .forEach(assignment -> refusedEntityIds
                        .add(assignment.getResponsibleEntity().getResponsibleId()));
        return eligibleEntities(occurrence).stream()
                .filter(entity -> !refusedEntityIds.contains(entity.getResponsibleId()))
                .toList();
    }

    public Set<Long> refusedEntityIds(Occurrence occurrence) {
        Set<Long> refusedEntityIds = new HashSet<>();
        assignmentRepository.findByOccurrence_OccurrenceIdOrderByAssignmentIdAsc(occurrence.getOccurrenceId())
                .stream()
                .filter(assignment -> assignment.getStatus() == AssignmentStatus.REFUSED)
                .forEach(assignment -> refusedEntityIds
                        .add(assignment.getResponsibleEntity().getResponsibleId()));
        return refusedEntityIds;
    }

    public boolean isEligible(ResponsibleEntity entity, Occurrence occurrence) {
        if (entity == null || occurrence == null) {
            return false;
        }
        Category category = occurrence.getCategory();
        if (category == null || entity.getCategories().stream()
                .noneMatch(item -> item.getCategoryId().equals(category.getCategoryId()))) {
            return false;
        }
        return entityScopeRepository.findByResponsibleEntity_ResponsibleId(entity.getResponsibleId())
                .stream()
                .map(territoryService::resolve)
                .anyMatch(territory -> territoryService.covers(territory, occurrence));
    }

    public DerivationRoute chooseDerivation(ResponsibleEntity entity, Occurrence occurrence) {
        List<DerivationMatch> matches = new ArrayList<>();
        for (Derivation derivation : derivationRepository
                .findByResponsibleEntity_ResponsibleId(entity.getResponsibleId())) {
            if (!derivation.isActive()) {
                continue;
            }
            int bestSpecificity = -1;
            for (DerivationScope scope : derivationScopeRepository
                    .findByDerivation_DerivationId(derivation.getDerivationId())) {
                TerritoryService.ResolvedTerritory territory = territoryService.resolve(scope);
                if (territoryService.covers(territory, occurrence)) {
                    bestSpecificity = Math.max(bestSpecificity, territory.level().specificity());
                }
            }
            if (bestSpecificity >= 0) {
                matches.add(new DerivationMatch(derivation, bestSpecificity));
            }
        }

        if (matches.isEmpty()) {
            return new DerivationRoute(null, RoutingIssue.NO_COMPATIBLE_DERIVATION);
        }
        int mostSpecific = matches.stream().mapToInt(DerivationMatch::specificity).max().orElseThrow();
        List<DerivationMatch> bestMatches = matches.stream()
                .filter(match -> match.specificity() == mostSpecific)
                .toList();
        if (bestMatches.size() > 1) {
            return new DerivationRoute(null, RoutingIssue.AMBIGUOUS_DERIVATION);
        }
        return new DerivationRoute(bestMatches.get(0).derivation(), null);
    }

    public record DerivationRoute(Derivation derivation, RoutingIssue issue) {
    }

    private record DerivationMatch(Derivation derivation, int specificity) {
    }
}
