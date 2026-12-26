package mz.co.zelaurbana.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.TeamLeaderRequest;
import mz.co.zelaurbana.dto.TeamRequest;
import mz.co.zelaurbana.dto.TeamResponse;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.TeamService;

@RestController
@RequestMapping("/teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PutMapping("/{id}")
    public TeamResponse update(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody TeamRequest request) {
        return teamService.update(actorId(actor), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User actor, @PathVariable Long id) {
        teamService.delete(actorId(actor), id);
    }

    @PutMapping("/{id}/leader")
    public TeamResponse assignLeader(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody TeamLeaderRequest request) {
        return teamService.assignLeader(actorId(actor), id, request);
    }

    private static Long actorId(User actor) {
        return actor == null ? null : actor.getUserId();
    }
}
