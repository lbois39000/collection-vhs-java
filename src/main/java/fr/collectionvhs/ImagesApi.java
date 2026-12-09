package fr.collectionvhs;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ImagesApi {
    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private final Path directory;

    ImagesApi(@Value("${vhs.image-directory}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath();
    }

    @GetMapping("/api/images/{filename:[a-zA-Z0-9_]+\\.(?:jpg|png|gif|webp)}")
    ResponseEntity<Resource> get(@PathVariable String filename) {
        Resource image = new ClassPathResource("posters/" + filename);
        if (!image.exists()) {
            image = new FileSystemResource(directory.resolve(filename));
        }
        if (!image.isReadable()) {
            return ResponseEntity.notFound().build();
        }
        String extension = filename.substring(filename.lastIndexOf('.') + 1);
        return ResponseEntity.ok().contentType(contentType(extension))
            .cacheControl(CacheControl.noStore()).body(image);
    }

    @PostMapping(value = "/api/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<StoredImage> upload(@RequestParam MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image vide");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE);
        }

        try (InputStream input = file.getInputStream()) {
            byte[] header = input.readNBytes(12);
            String extension = extension(header);
            if (extension == null || !contentType(extension).toString().equals(file.getContentType())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Format d’image non pris en charge");
            }

            Files.createDirectories(directory);
            String name = UUID.randomUUID().toString().replace("-", "") + "." + extension;
            Path temp = Files.createTempFile(directory, "upload-", ".tmp");
            try {
                try (var output = Files.newOutputStream(temp)) {
                    output.write(header);
                    input.transferTo(output);
                }
                Files.move(temp, directory.resolve(name), StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
            return ResponseEntity.status(HttpStatus.CREATED).body(new StoredImage(name, file.getContentType()));
        }
    }

    private static String extension(byte[] header) {
        if (header.length < 12) {
            return null;
        }
        var signature = java.util.HexFormat.of().formatHex(header);
        if (signature.startsWith("ffd8ff")) {
            return "jpg";
        }
        if (signature.startsWith("89504e470d0a1a0a")) {
            return "png";
        }
        if (signature.startsWith("474946383761") || signature.startsWith("474946383961")) {
            return "gif";
        }
        if (signature.startsWith("52494646") && signature.endsWith("57454250")) {
            return "webp";
        }
        return null;
    }

    private static MediaType contentType(String extension) {
        return MediaType.parseMediaType("image/" + ("jpg".equals(extension) ? "jpeg" : extension));
    }

    record StoredImage(String fileName, String contentType) {}
}
