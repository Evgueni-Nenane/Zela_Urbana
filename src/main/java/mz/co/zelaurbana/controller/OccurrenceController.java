package mz.co.zelaurbana.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import mz.co.zelaurbana.dto.CreateOccurrenceRequest;
import mz.co.zelaurbana.dto.EligibleEntityResponse;
import mz.co.zelaurbana.dto.OccurrenceAssignmentResponse;
import mz.co.zelaurbana.dto.OccurrenceResponse;
import mz.co.zelaurbana.dto.PublicOccurrenceResponse;
import mz.co.zelaurbana.dto.RespondAssignmentRequest;
import mz.co.zelaurbana.dto.SelectEntityRequest;
import mz.co.zelaurbana.dto.SelectTeamRequest;
import mz.co.zelaurbana.dto.StatusHistoryResponse;
import mz.co.zelaurbana.dto.TeamAssignmentResponse;
import mz.co.zelaurbana.dto.UpdateOccurrenceRequest;
import mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.EvidenceService;
import mz.co.zelaurbana.service.OccurrenceAssignmentService;
import mz.co.zelaurbana.service.OccurrenceService;
import mz.co.zelaurbana.service.PublicOccurrenceService;

@RestController
@RequestMapping("/occurrences")
public class OccurrenceController {

    private final OccurrenceService occurrenceService;
    private final OccurrenceAssignmentService assignmentService;
    private final EvidenceService evidenceService;
    private final PublicOccurrenceService publicOccurrenceService;

    public OccurrenceController(OccurrenceService occurrenceService,
            OccurrenceAssignmentService assignmentService,
            EvidenceService evidenceService,
            PublicOccurrenceService publicOccurrenceService) {
        this.occurrenceService = occurrenceService;
        this.assignmentService = assignmentService;
        this.evidenceService = evidenceService;
        this.publicOccurrenceService = publicOccurrenceService;
    }

    @GetMapping
    public List<OccurrenceResponse> listAll(@AuthenticationPrincipal User actor) {
        return occurrenceService.getAllOccurrences(actorId(actor)).stream()
                .map(OccurrenceResponse::from)
                .toList();
    }

    @GetMapping("/mine")
    public List<PublicOccurrenceResponse> listMine(@AuthenticationPrincipal User actor) {
        return publicOccurrenceService.listMine(actorId(actor));
    }

    @GetMapping("/{id}")
    public OccurrenceResponse getById(@AuthenticationPrincipal User actor, @PathVariable String id) {
        return OccurrenceResponse.from(occurrenceService.getById(actorId(actor), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OccurrenceResponse createOccurrence(@AuthenticationPrincipal User actor,
            @RequestBody CreateOccurrenceRequest request) {
        return OccurrenceResponse.from(occurrenceService.createOccurrence(actorId(actor), request));
    }

    @PutMapping("/{id}")
    public OccurrenceResponse updateOccurrence(@AuthenticationPrincipal User actor,
            @PathVariable String id, @RequestBody UpdateOccurrenceRequest request) {
        return OccurrenceResponse.from(occurrenceService.updateOccurrence(actorId(actor), id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOccurrence(@AuthenticationPrincipal User actor, @PathVariable String id) {
        occurrenceService.deleteOccurrence(actorId(actor), id);
    }

    @PostMapping(
            value = "/{occurrenceId}/images",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public OccurrenceResponse uploadImages(@AuthenticationPrincipal User actor,
            @PathVariable String occurrenceId,
            @RequestParam("images") List<MultipartFile> images) throws IOException {
        Long actorId = actorId(actor);
        evidenceService.createEvidences(actorId, images, occurrenceId);
        return OccurrenceResponse.from(occurrenceService.getById(actorId, occurrenceId));
    }

    @PutMapping("/{id}/status")
    public OccurrenceResponse updateStatus(@AuthenticationPrincipal User actor,
            @PathVariable String id, @RequestBody UpdateOccurrenceStatusRequest request) {
        return OccurrenceResponse.from(assignmentService.updateStatus(actorId(actor), id, request));
    }

    @PostMapping("/{id}/entity-response")
    public OccurrenceResponse respondToAssignment(@AuthenticationPrincipal User actor,
            @PathVariable String id, @RequestBody RespondAssignmentRequest request) {
        return OccurrenceResponse.from(assignmentService.respond(actorId(actor), id, request));
    }

    @PostMapping("/{id}/entity-selection")
    public OccurrenceResponse selectEntity(@AuthenticationPrincipal User actor,
            @PathVariable String id, @RequestBody SelectEntityRequest request) {
        return OccurrenceResponse.from(assignmentService.selectEntity(actorId(actor), id, request));
    }

    @PostMapping("/{id}/redistribute")
    public OccurrenceResponse redistribute(@AuthenticationPrincipal User actor, @PathVariable String id) {
        return OccurrenceResponse.from(assignmentService.redistribute(actorId(actor), id));
    }

    @GetMapping("/{id}/eligible-entities")
    public List<EligibleEntityResponse> eligibleEntities(@AuthenticationPrincipal User actor,
            @PathVariable String id) {
        return assignmentService.eligibleEntities(actorId(actor), id);
    }

    @PostMapping("/{id}/team-selection")
    public OccurrenceResponse selectTeam(@AuthenticationPrincipal User actor,
            @PathVariable String id, @RequestBody SelectTeamRequest request) {
        return OccurrenceResponse.from(assignmentService.selectTeam(actorId(actor), id, request));
    }

    @GetMapping("/{id}/assignments")
    public List<OccurrenceAssignmentResponse> assignmentHistory(@AuthenticationPrincipal User actor,
            @PathVariable String id) {
        return assignmentService.assignmentHistory(actorId(actor), id);
    }

    @GetMapping("/{id}/team-assignments")
    public List<TeamAssignmentResponse> teamAssignmentHistory(@AuthenticationPrincipal User actor,
            @PathVariable String id) {
        return assignmentService.teamAssignmentHistory(actorId(actor), id);
    }

    @GetMapping("/{id}/history")
    public List<StatusHistoryResponse> statusHistory(@AuthenticationPrincipal User actor,
            @PathVariable String id) {
        return assignmentService.statusHistory(actorId(actor), id);
    }

    private static Long actorId(User actor) {
        return actor == null ? null : actor.getUserId();
    }
}
