package mz.co.zelaurbana.service;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.Permission;
import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.entity.Role;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.repository.UserRepository;

@Service
public class AccessService {

    private final UserRepository userRepository;

    public AccessService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public User findActor(Long actorId) {
        if (actorId == null) {
            throw new ForbiddenException("Autenticação necessária");
        }
        return userRepository.findWithAccessById(actorId)
                .orElseThrow(() -> new ForbiddenException("Sessão inválida"));
    }

    @Transactional(readOnly = true)
    public User requirePermission(Long actorId, String permissionName) {
        User actor = findActor(actorId);
        if (!hasPermission(actor, permissionName)) {
            throw new ForbiddenException("Permissão insuficiente: " + permissionName);
        }
        return actor;
    }

    public boolean hasPermission(User user, String permissionName) {
        Role role = user == null ? null : user.getRole();
        if (role == null) {
            return false;
        }
        Set<Permission> permissions = role.getPermissions();
        if (permissions == null || permissions.isEmpty()) {
            return false;
        }
        return permissions.stream()
                .map(Permission::getName)
                .collect(Collectors.toSet())
                .contains(permissionName);
    }

    public boolean isEntityHead(User user, ResponsibleEntity entity) {
        return user != null && entity != null
                && entity.getHeadUser() != null
                && user.getUserId() != null
                && user.getUserId().equals(entity.getHeadUser().getUserId());
    }

    public void requireEntityHead(User actor, ResponsibleEntity entity) {
        if (!isEntityHead(actor, entity)) {
            throw new ForbiddenException(
                    "Apenas o chefe da entidade pode gerir a estrutura organizacional");
        }
    }

    public boolean isOwnEntityHead(User actor) {
        ResponsibleEntity entity = actor == null ? null : actor.getResponsibleEntity();
        return entity != null && isEntityHead(actor, entity);
    }

    public boolean belongsToEntity(User actor, Long entityId) {
        return actor != null && actor.getResponsibleEntity() != null
                && actor.getResponsibleEntity().getResponsibleId().equals(entityId);
    }

    public boolean hasOccurrenceVisibilityScope(User actor) {
        if (actor == null) {
            return false;
        }
        if (hasAnyPermission(actor, Permissions.VIEW_ALL_OCCURRENCES, Permissions.MANAGE_OCCURRENCES,
                Permissions.DISTRIBUTE_OCCURRENCE) || isOwnEntityHead(actor)) {
            return true;
        }
        if (hasPermission(actor, Permissions.RESPOND_ASSIGNED_OCCURRENCE)
                && actor.getResponsibleEntity() != null) {
            return true;
        }
        if (actor.getDerivation() != null && hasAnyPermission(actor,
                Permissions.VIEW_DERIVATION_OCCURRENCES, Permissions.TRIAGE_OCCURRENCE)) {
            return true;
        }
        return actor.getTeam() != null && hasAnyPermission(actor,
                Permissions.VIEW_TEAM_OCCURRENCES, Permissions.UPDATE_OCCURRENCE_STATUS);
    }

    public boolean canViewOccurrence(User actor, Occurrence occurrence) {
        if (actor == null || occurrence == null) {
            return false;
        }
        if (hasAnyPermission(actor, Permissions.VIEW_ALL_OCCURRENCES, Permissions.MANAGE_OCCURRENCES,
                Permissions.DISTRIBUTE_OCCURRENCE)) {
            return true;
        }
        boolean sameEntity = occurrence.getResponsibleEntity() != null
                && actor.getResponsibleEntity() != null
                && occurrence.getResponsibleEntity().getResponsibleId()
                        .equals(actor.getResponsibleEntity().getResponsibleId());
        if (sameEntity && (isOwnEntityHead(actor)
                || hasPermission(actor, Permissions.RESPOND_ASSIGNED_OCCURRENCE))) {
            return true;
        }
        boolean sameDerivation = occurrence.getDerivation() != null
                && actor.getDerivation() != null
                && occurrence.getDerivation().getDerivationId()
                        .equals(actor.getDerivation().getDerivationId());
        if (sameDerivation && hasAnyPermission(actor,
                Permissions.VIEW_DERIVATION_OCCURRENCES, Permissions.TRIAGE_OCCURRENCE)) {
            return true;
        }
        boolean sameTeam = occurrence.getTeam() != null
                && actor.getTeam() != null
                && occurrence.getTeam().getTeamId().equals(actor.getTeam().getTeamId());
        return sameTeam && hasAnyPermission(actor,
                Permissions.VIEW_TEAM_OCCURRENCES, Permissions.UPDATE_OCCURRENCE_STATUS);
    }

    public void requireCanViewOccurrence(User actor, Occurrence occurrence) {
        if (!canViewOccurrence(actor, occurrence)) {
            throw new ForbiddenException("Sem permissão para consultar esta ocorrência");
        }
    }

    public boolean hasAnyPermission(User user, String... permissionNames) {
        for (String permissionName : permissionNames) {
            if (hasPermission(user, permissionName)) {
                return true;
            }
        }
        return false;
    }
}
