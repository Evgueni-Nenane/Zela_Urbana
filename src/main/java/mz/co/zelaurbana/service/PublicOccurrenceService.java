package mz.co.zelaurbana.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.dto.PublicOccurrenceResponse;
import mz.co.zelaurbana.dto.PublicStatusHistoryResponse;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import mz.co.zelaurbana.repository.StatusHistoryRepository;

@Service
public class PublicOccurrenceService {

    private final OccurrenceRepository occurrenceRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final AccessService accessService;

    public PublicOccurrenceService(OccurrenceRepository occurrenceRepository,
            StatusHistoryRepository statusHistoryRepository,
            AccessService accessService) {
        this.occurrenceRepository = occurrenceRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<Occurrence> listAll() {
        return occurrenceRepository.findAllByOrderByRegistrationDateDesc();
    }

    @Transactional(readOnly = true)
    public Occurrence get(String occurrenceId) {
        return occurrenceRepository.findById(occurrenceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ocorrência não encontrada: " + occurrenceId));
    }

    @Transactional(readOnly = true)
    public List<PublicStatusHistoryResponse> publicHistory(String occurrenceId) {
        get(occurrenceId);
        return statusHistoryRepository
                .findByOccurrence_OccurrenceIdOrderByStatusHistoryIdAsc(occurrenceId)
                .stream()
                .map(PublicStatusHistoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicOccurrenceResponse> listMine(Long actorId) {
        User actor = accessService.findActor(actorId);
        return occurrenceRepository
                .findByCreatedBy_UserIdOrderByRegistrationDateDesc(actor.getUserId())
                .stream()
                .map(PublicOccurrenceResponse::from)
                .toList();
    }
}
