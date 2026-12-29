package mz.co.zelaurbana.service;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.CreateOccurrenceRequest;
import mz.co.zelaurbana.dto.UpdateOccurrenceRequest;
import mz.co.zelaurbana.dto.UpdateOccurrenceStatusRequest;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ForbiddenException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.OccurrenceRepository;

@Service
public class OccurrenceService {

    private static final String INITIALS = "MPT";
    private static final int TITLE_MAX_LENGTH = 150;
    private static final int STREET_MAX_LENGTH = 150;

    private final OccurrenceRepository occurrenceRepository;
    private final CategoryService categoryService;
    private final LocationResolutionService locationResolutionService;
    private final OccurrenceAssignmentService assignmentService;
    private final AccessService accessService;
    private final AuditService auditService;

    public OccurrenceService(OccurrenceRepository occurrenceRepository,
            CategoryService categoryService,
            LocationResolutionService locationResolutionService,
            OccurrenceAssignmentService assignmentService,
            AccessService accessService,
            AuditService auditService) {
        this.occurrenceRepository = occurrenceRepository;
        this.categoryService = categoryService;
        this.locationResolutionService = locationResolutionService;
        this.assignmentService = assignmentService;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Occurrence> getAllOccurrences(Long actorId) {
        User actor = accessService.findActor(actorId);
        if (!accessService.hasOccurrenceVisibilityScope(actor)) {
            throw new ForbiddenException("Sem permissão para consultar ocorrências");
        }
        return occurrenceRepository.findAll().stream()
                .filter(occurrence -> accessService.canViewOccurrence(actor, occurrence))
                .toList();
    }

    @Transactional(readOnly = true)
    public Occurrence getById(Long actorId, String occurrenceId) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        accessService.requireCanViewOccurrence(actor, occurrence);
        return occurrence;
    }

    @Transactional
    public Occurrence createOccurrence(Long actorId, CreateOccurrenceRequest request) {
        User actor = accessService.findActor(actorId);
        if (request == null) {
            throw new BadRequestException("Dados da ocorrência são obrigatórios");
        }
        String title = requiredText(request.title(), "title", TITLE_MAX_LENGTH);
        String description = requiredText(request.description(), "description");
        String street = optionalText(request.street(), "street", STREET_MAX_LENGTH);
        if (request.categoryId() == null) {
            throw new BadRequestException("O campo 'categoryId' é obrigatório");
        }
        double latitude = request.latitude();
        double longitude = request.longitude();
        validateCoordinates(latitude, longitude);

        LocationResolutionService.ResolvedLocation location =
                locationResolutionService.resolve(latitude, longitude);
        Category category = categoryService.getCategoryById(request.categoryId());

        Occurrence occurrence = new Occurrence();
        occurrence.setOccurrenceId(generateId());
        occurrence.setTitle(title);
        occurrence.setDescription(description);
        occurrence.setStreet(street);
        occurrence.setCoordinate(coordinate(longitude, latitude));
        occurrence.setStatus(OccurrenceStatus.PENDING);
        occurrence.setRegistrationDate(LocalDateTime.now());
        occurrence.setCategory(category);
        occurrence.setProvince(location.province());
        occurrence.setDistrict(location.district());
        occurrence.setNeighborhood(location.neighborhood());
        occurrence.setAdministrativePost(location.administrativePost());
        occurrence.setCreatedBy(actor);
        occurrence = occurrenceRepository.save(occurrence);

        assignmentService.autoDistribute(occurrence);
        auditService.record(actor, AuditAction.OCCURRENCE_CREATED,
                "Occurrence: " + occurrence.getOccurrenceId(),
                "Registada ocorrência: " + occurrence.getTitle());
        return occurrence;
    }

    @Transactional
    public Occurrence updateOccurrence(Long actorId, String occurrenceId, UpdateOccurrenceRequest request) {
        User actor = accessService.findActor(actorId);
        Occurrence occurrence = findOccurrence(occurrenceId);
        if (request == null) {
            throw new BadRequestException("Dados da ocorrência são obrigatórios");
        }

        boolean hasDetails = request.title() != null || request.description() != null
                || request.street() != null || request.categoryId() != null
                || request.latitude() != null || request.longitude() != null;
        if (!hasDetails) {
            if (request.status() == null) {
                throw new BadRequestException("Nenhum campo para actualizar");
            }
            return assignmentService.changeStatus(actor, occurrence, request.status(), null);
        }

        if (!accessService.hasPermission(actor, Permissions.MANAGE_OCCURRENCES)) {
            throw new ForbiddenException("Sem permissão para editar os detalhes da ocorrência");
        }

        boolean categoryChanged = false;
        boolean locationChanged = false;
        if (request.title() != null) {
            occurrence.setTitle(requiredText(request.title(), "title", TITLE_MAX_LENGTH));
        }
        if (request.description() != null) {
            occurrence.setDescription(requiredText(request.description(), "description"));
        }
        if (request.street() != null) {
            occurrence.setStreet(optionalText(request.street(), "street", STREET_MAX_LENGTH));
        }
        if (request.categoryId() != null
                && !request.categoryId().equals(occurrence.getCategory().getCategoryId())) {
            occurrence.setCategory(categoryService.getCategoryById(request.categoryId()));
            categoryChanged = true;
        }
        if (request.latitude() != null || request.longitude() != null) {
            if (request.latitude() == null || request.longitude() == null) {
                throw new BadRequestException("Indique latitude e longitude");
            }
            validateCoordinates(request.latitude(), request.longitude());
            LocationResolutionService.ResolvedLocation location =
                    locationResolutionService.resolve(request.latitude(), request.longitude());
            occurrence.setCoordinate(coordinate(request.longitude(), request.latitude()));
            occurrence.setProvince(location.province());
            occurrence.setDistrict(location.district());
            occurrence.setNeighborhood(location.neighborhood());
            occurrence.setAdministrativePost(location.administrativePost());
            locationChanged = true;
        }
        if (request.status() != null && request.status() != occurrence.getStatus()) {
            assignmentService.changeStatus(actor, occurrence, request.status(), null);
        }

        if (locationChanged || categoryChanged) {
            assignmentService.reevaluateAfterDetailsChange(occurrence, actor, locationChanged);
        }
        occurrence.setLastUpdateDate(LocalDateTime.now());
        Occurrence saved = occurrenceRepository.save(occurrence);
        auditService.record(actor, AuditAction.OCCURRENCE_UPDATED,
                "Occurrence: " + saved.getOccurrenceId(),
                "Actualizada ocorrência: " + saved.getTitle());
        return saved;
    }

    @Transactional
    public void deleteOccurrence(Long actorId, String occurrenceId) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_OCCURRENCES);
        Occurrence occurrence = findOccurrence(occurrenceId);
        assignmentService.deleteHistory(occurrenceId);
        occurrenceRepository.delete(occurrence);
        auditService.record(actor, AuditAction.OCCURRENCE_DELETED,
                "Occurrence: " + occurrenceId,
                "Removida ocorrência: " + occurrence.getTitle());
    }

    private Occurrence findOccurrence(String occurrenceId) {
        return occurrenceRepository.findById(occurrenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Ocorrência não encontrada: " + occurrenceId));
    }

    private String generateId() {
        int year = LocalDate.now().getYear();
        SecureRandom random = new SecureRandom();
        return INITIALS + "-" + year + "-" + String.format("%06d", random.nextInt(1000000));
    }

    private Point coordinate(double longitude, double latitude) {
        GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
        return geometryFactory.createPoint(new Coordinate(longitude, latitude));
    }

    private static void validateCoordinates(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180) {
            throw new BadRequestException("Coordenadas inválidas");
        }
    }

    private static String requiredText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("O campo '" + field + "' é obrigatório");
        }
        return value.trim();
    }

    private static String requiredText(String value, String field, int maxLength) {
        String trimmed = requiredText(value, field);
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo '" + field + "' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }

    private static String optionalText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo '" + field + "' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }
}
