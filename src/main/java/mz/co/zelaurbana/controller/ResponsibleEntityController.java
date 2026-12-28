package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.CreateResponsibleEntityRequest;
import mz.co.zelaurbana.dto.DerivationRequest;
import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.EntityScopeBatchResponse;
import mz.co.zelaurbana.dto.ResponsibleEntityResponse;
import mz.co.zelaurbana.dto.RoleRequest;
import mz.co.zelaurbana.dto.RoleResponse;
import mz.co.zelaurbana.dto.ScopeBatchRequest;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.dto.UpdateResponsibleEntityRequest;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.DerivationService;
import mz.co.zelaurbana.service.ResponsibleEntityService;
import mz.co.zelaurbana.service.RoleService;

@RestController
@RequestMapping("/responsible-entities")
public class ResponsibleEntityController {

    private final ResponsibleEntityService responsibleEntityService;
    private final DerivationService derivationService;
    private final RoleService roleService;

    public ResponsibleEntityController(ResponsibleEntityService responsibleEntityService,
            DerivationService derivationService,
            RoleService roleService) {
        this.responsibleEntityService = responsibleEntityService;
        this.derivationService = derivationService;
        this.roleService = roleService;
    }

    @GetMapping
    public List<ResponsibleEntityResponse> list(@AuthenticationPrincipal User actor) {
        return responsibleEntityService.getAll(actorId(actor));
    }

    @GetMapping("/{id}")
    public ResponsibleEntityResponse getById(@AuthenticationPrincipal User actor, @PathVariable Long id) {
        return responsibleEntityService.getById(actorId(actor), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponsibleEntityResponse create(@AuthenticationPrincipal User actor,
            @RequestBody CreateResponsibleEntityRequest request) {
        return responsibleEntityService.create(actorId(actor), request);
    }

    @PutMapping("/{id}")
    public ResponsibleEntityResponse update(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody UpdateResponsibleEntityRequest request) {
        return responsibleEntityService.update(actorId(actor), id, request);
    }

    @PostMapping("/{id}/scopes")
    public ResponsibleEntityResponse addScope(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody ScopeRequest request) {
        return responsibleEntityService.addScope(actorId(actor), id, request);
    }

    @PostMapping("/{id}/scopes/batch")
    public EntityScopeBatchResponse addScopes(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody ScopeBatchRequest request) {
        return responsibleEntityService.addScopes(actorId(actor), id, request);
    }

    @DeleteMapping("/{id}/scopes/{scopeId}")
    public ResponsibleEntityResponse removeScope(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @PathVariable Long scopeId) {
        return responsibleEntityService.removeScope(actorId(actor), id, scopeId);
    }

    @GetMapping("/{id}/derivations")
    public List<DerivationResponse> listDerivations(@AuthenticationPrincipal User actor,
            @PathVariable Long id) {
        return derivationService.listByEntity(actorId(actor), id);
    }

    @PostMapping("/{id}/derivations")
    @ResponseStatus(HttpStatus.CREATED)
    public DerivationResponse createDerivation(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody DerivationRequest request) {
        return derivationService.create(actorId(actor), id, request);
    }

    @PostMapping("/{id}/roles")
    @ResponseStatus(HttpStatus.CREATED)
    public RoleResponse createRole(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody RoleRequest request) {
        return roleService.createEntityRole(actorId(actor), id, request);
    }

    private static Long actorId(User actor) {
        return actor == null ? null : actor.getUserId();
    }
}
