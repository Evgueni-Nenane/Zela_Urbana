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

import mz.co.zelaurbana.dto.DerivationRequest;
import mz.co.zelaurbana.dto.DerivationResponse;
import mz.co.zelaurbana.dto.DerivationScopeBatchResponse;
import mz.co.zelaurbana.dto.ScopeBatchRequest;
import mz.co.zelaurbana.dto.ScopeRequest;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.DerivationService;

@RestController
@RequestMapping("/derivations")
public class DerivationController {

    private final DerivationService derivationService;

    public DerivationController(DerivationService derivationService) {
        this.derivationService = derivationService;
    }

    @PutMapping("/{id}")
    public DerivationResponse update(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody DerivationRequest request) {
        return derivationService.update(actorId(actor), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User actor, @PathVariable Long id) {
        derivationService.delete(actorId(actor), id);
    }

    @PostMapping("/{id}/scopes")
    public DerivationResponse addScope(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody ScopeRequest request) {
        return derivationService.addScope(actorId(actor), id, request);
    }

    @PostMapping("/{id}/scopes/batch")
    public DerivationScopeBatchResponse addScopes(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody ScopeBatchRequest request) {
        return derivationService.addScopes(actorId(actor), id, request);
    }

    @DeleteMapping("/{id}/scopes/{scopeId}")
    public DerivationResponse removeScope(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @PathVariable Long scopeId) {
        return derivationService.removeScope(actorId(actor), id, scopeId);
    }

    private static Long actorId(User actor) {
        return actor == null ? null : actor.getUserId();
    }
}
