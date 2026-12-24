package mz.co.zelaurbana.controller;

import mz.co.zelaurbana.dto.CreateOccurrenceRequest;
import mz.co.zelaurbana.dto.OccurrenceResponse;
import mz.co.zelaurbana.dto.UpdateOccurrenceRequest;
import mz.co.zelaurbana.service.EvidenceService;
import mz.co.zelaurbana.service.OccurrenceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/occurrences")
public class OccurrenceController {

    private final OccurrenceService occurrenceService;
    private final EvidenceService evidenceService;

    public OccurrenceController(OccurrenceService occurrenceService, EvidenceService evidenceService) {
        this.occurrenceService = occurrenceService;
        this.evidenceService = evidenceService;
    }

    @GetMapping
    public List<OccurrenceResponse> listAll() {
        return occurrenceService.getAllOccurrences().stream()
                .map(OccurrenceResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public OccurrenceResponse getById(@PathVariable String id) {
        return OccurrenceResponse.from(occurrenceService.getById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OccurrenceResponse createOccurrence(@RequestBody CreateOccurrenceRequest request) {
        return OccurrenceResponse.from(occurrenceService.createOccurrence(request));
    }

    @PutMapping("/{id}")
    public OccurrenceResponse updateOccurrence(@PathVariable String id, @RequestBody UpdateOccurrenceRequest request) {
        return OccurrenceResponse.from(occurrenceService.updateOccurrence(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOccurrence(@PathVariable String id) {
        occurrenceService.deleteOccurrence(id);
    }

    @PostMapping(
            value = "/{occurrenceId}/images",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public OccurrenceResponse uploadImages(@PathVariable String occurrenceId, @RequestParam("images")List<MultipartFile> images) throws IOException {
        evidenceService.createEvidences(images, occurrenceId);
        return OccurrenceResponse.from(occurrenceService.getById(occurrenceId));
    }
}
