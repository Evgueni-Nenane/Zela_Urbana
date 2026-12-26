package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.PermissionResponse;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.RoleService;

@RestController
@RequestMapping("/permissions")
public class PermissionController {

    private final RoleService roleService;

    public PermissionController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    public List<PermissionResponse> list(@AuthenticationPrincipal User actor) {
        Long actorId = actor == null ? null : actor.getUserId();
        return roleService.listPermissions(actorId);
    }
}
