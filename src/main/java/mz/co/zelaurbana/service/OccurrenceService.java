package mz.co.zelaurbana.service;

import mz.co.zelaurbana.dto.CreateOccurrenceRequest;
import mz.co.zelaurbana.dto.UpdateOccurrenceRequest;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.entity.OccurrenceStatus;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.OccurrenceRepository;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.geom.Point;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class OccurrenceService {

    private static final String INITIALS = "MPT";
    private static final int TITLE_MAX_LENGTH = 150;
    private static final int STREET_MAX_LENGTH = 150;

    private final OccurrenceRepository occurrenceRepository;
    private final CategoryService categoryService;
    private final LocationResolutionService locationResolutionService;

    public OccurrenceService(
            OccurrenceRepository occurrenceRepository,
            CategoryService categoryService,
            LocationResolutionService locationResolutionService
    ) {
        this.occurrenceRepository = occurrenceRepository;
        this.categoryService = categoryService;
        this.locationResolutionService = locationResolutionService;
    }

    @Transactional(readOnly = true)
    public List<Occurrence> getAllOccurrences() {
        return occurrenceRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Occurrence getById(String occurrenceId) {
        return findOccurrence(occurrenceId);
    }

    @Transactional
    public Occurrence createOccurrence(CreateOccurrenceRequest request) {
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

        String occurrenceId = generateId();
        Point coordinate = coordinate(longitude, latitude);
        LocalDateTime registrationDate = LocalDateTime.now();
        Category category = categoryService.getCategoryById(request.categoryId());

        Occurrence occurrence = new Occurrence(
                occurrenceId,
                title,
                description,
                street,
                coordinate,
                OccurrenceStatus.PENDING,
                registrationDate,
                null,
                category,
                location.province(),
                location.district(),
                location.neighborhood(),
                location.administrativePost(),
                new ArrayList<>()
        );

        return occurrenceRepository.save(occurrence);
    }

    @Transactional
    public Occurrence updateOccurrence(String occurrenceId, UpdateOccurrenceRequest request) {
        Occurrence occurrence = findOccurrence(occurrenceId);
        if (request == null) {
            throw new BadRequestException("Dados da ocorrência são obrigatórios");
        }

        if (request.title() != null) {
            occurrence.setTitle(requiredText(request.title(), "title", TITLE_MAX_LENGTH));
        }
        if (request.description() != null) {
            occurrence.setDescription(requiredText(request.description(), "description"));
        }
        if (request.street() != null) {
            occurrence.setStreet(optionalText(request.street(), "street", STREET_MAX_LENGTH));
        }
        if (request.categoryId() != null) {
            occurrence.setCategory(categoryService.getCategoryById(request.categoryId()));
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
        }
        if (request.status() != null) {
            occurrence.setStatus(request.status());
        }
        occurrence.setLastUpdateDate(LocalDateTime.now());

        return occurrenceRepository.save(occurrence);
    }

    @Transactional
    public void deleteOccurrence(String occurrenceId) {
        Occurrence occurrence = findOccurrence(occurrenceId);
        occurrenceRepository.delete(occurrence);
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
