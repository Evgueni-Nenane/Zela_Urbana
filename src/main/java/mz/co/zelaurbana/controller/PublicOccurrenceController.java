package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.PublicOccurrenceResponse;
import mz.co.zelaurbana.dto.PublicStatusHistoryResponse;
import mz.co.zelaurbana.service.PublicOccurrenceService;

@RestController
@RequestMapping("/public/occurrences")
public class PublicOccurrenceController {

    private final PublicOccurrenceService publicOccurrenceService;

    public PublicOccurrenceController(PublicOccurrenceService publicOccurrenceService) {
        this.publicOccurrenceService = publicOccurrenceService;
    }

    @GetMapping
    public List<PublicOccurrenceResponse> list() {
        return publicOccurrenceService.listAll().stream()
                .map(PublicOccurrenceResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public PublicOccurrenceResponse getById(@PathVariable String id) {
        return PublicOccurrenceResponse.from(publicOccurrenceService.get(id));
    }

    @GetMapping("/{id}/history")
    public List<PublicStatusHistoryResponse> history(@PathVariable String id) {
        return publicOccurrenceService.publicHistory(id);
    }
}
