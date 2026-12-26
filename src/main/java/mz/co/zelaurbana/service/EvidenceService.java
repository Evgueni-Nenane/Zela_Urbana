package mz.co.zelaurbana.service;

import mz.co.zelaurbana.entity.Evidence;
import mz.co.zelaurbana.entity.Occurrence;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.repository.EvidenceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class EvidenceService {

    private static final Map<String, String> FORMATS = Map.of(
            "png", "image/png",
            "jpeg", "image/jpeg",
            "jpg", "image/jpeg"
    );
    private static final Map<String, String> EXTENSIONS = Map.of(
            "png", "png",
            "jpeg", "jpg",
            "jpg", "jpg"
    );

    @Value("${app.storage.location}")
    private String storageLocation;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    private final EvidenceRepository evidenceRepository;
    private final OccurrenceService occurrenceService;

    public EvidenceService(EvidenceRepository evidenceRepository, OccurrenceService occurrenceService) {
        this.evidenceRepository = evidenceRepository;
        this.occurrenceService = occurrenceService;
    }

    @Transactional(rollbackFor = Exception.class)
    public void createEvidences(Long actorId, List<MultipartFile> images, String occurrenceId) throws IOException {
        if (images == null || images.isEmpty()) {
            throw new BadRequestException("Nenhuma imagem recebida");
        }

        Occurrence occurrence = occurrenceService.getById(actorId, occurrenceId);
        List<Path> written = new ArrayList<>();
        try {
            for (MultipartFile image : images) {
                written.add(createEvidence(image, occurrence));
            }
        } catch (IOException | RuntimeException exception) {
            for (Path path : written) {
                deleteQuietly(path);
            }
            throw exception;
        }
    }

    private Path createEvidence(MultipartFile image, Occurrence occurrence) throws IOException {
        if (image == null || image.isEmpty() || image.getSize() == 0) {
            throw new BadRequestException("Nenhuma imagem recebida");
        }
        String format = validFormat(image);
        if (format == null) {
            throw new BadRequestException("A imagem não é suportada");
        }

        Path directory = Path.of(storageLocation).toAbsolutePath().normalize();
        Files.createDirectories(directory);
        String fileName = UUID.randomUUID() + "." + EXTENSIONS.get(format);
        Path destiny = directory.resolve(fileName).normalize();
        if (!destiny.startsWith(directory)) {
            throw new BadRequestException("A imagem não é suportada");
        }

        try {
            image.transferTo(destiny);
            String fileUrl = contextPath + "/uploads/images/" + fileName;
            LocalDateTime uploadedAt = LocalDateTime.now();

            Evidence evidence = new Evidence();
            evidence.setFileType(FORMATS.get(format));
            evidence.setFileUrl(fileUrl);
            evidence.setUploadedAt(uploadedAt);
            evidence.setOccurrence(occurrence);

            evidenceRepository.save(evidence);
            return destiny;
        } catch (IOException | RuntimeException exception) {
            deleteQuietly(destiny);
            throw exception;
        }
    }

    private static String validFormat(MultipartFile image) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(image.getInputStream())) {
            if (input == null) {
                return null;
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!FORMATS.containsKey(format)) {
                    return null;
                }
                return reader.read(0) != null ? format : null;
            } finally {
                reader.dispose();
            }
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            /* limpeza do ficheiro temporário */
        }
    }
}
