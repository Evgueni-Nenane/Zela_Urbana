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

import mz.co.zelaurbana.dto.ChangePasswordRequest;
import mz.co.zelaurbana.dto.CreateUserRequest;
import mz.co.zelaurbana.dto.UpdateUserRequest;
import mz.co.zelaurbana.dto.UserOrganizationRequest;
import mz.co.zelaurbana.dto.UserResponse;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.UserService;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserResponse> list(@AuthenticationPrincipal User actor) {
        return userService.getAllUsers(actorId(actor)).stream()
                .map(UserResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public UserResponse getById(@AuthenticationPrincipal User actor, @PathVariable Long id) {
        return UserResponse.from(userService.getUser(actorId(actor), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@AuthenticationPrincipal User actor,
            @RequestBody CreateUserRequest request) {
        return UserResponse.from(userService.createUser(actorId(actor), request));
    }

    @PutMapping("/{id}")
    public UserResponse update(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody UpdateUserRequest request) {
        return UserResponse.from(userService.updateUser(actorId(actor), id, request));
    }

    @PutMapping("/{id}/organization")
    public UserResponse updateOrganization(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody UserOrganizationRequest request) {
        return UserResponse.from(userService.updateOrganization(actorId(actor), id, request));
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody ChangePasswordRequest request) {
        userService.changePasswordAs(actorId(actor), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User actor, @PathVariable Long id) {
        userService.deleteUser(actorId(actor), id);
    }

    private static Long actorId(User actor) {
        return actor == null ? null : actor.getUserId();
    }
}
