package com.techdesk.file.attachment.storage;

import com.techdesk.file.attachment.exception.FileNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

// Local disk implementation of FileStorageProvider.
// Files are stored under <baseDir>/<tenantSchema>/<uuid>-<safeName>.
// The UUID prefix prevents collisions; the tenant subfolder prevents cross-tenant path guessing.
@Component
public class LocalDiskFileStorageProvider implements FileStorageProvider {

    private final Path baseDir;

    public LocalDiskFileStorageProvider(
            @Value("${file.storage.base-dir:/app/uploads}") String baseDirPath) {
        this.baseDir = Paths.get(baseDirPath).toAbsolutePath().normalize();
    }

    @Override
    public String store(byte[] content, String originalFilename, String tenantSchema) {
        try {
            Path tenantDir = baseDir.resolve(tenantSchema);
            Files.createDirectories(tenantDir);

            String safeName = sanitize(originalFilename);
            String filename = UUID.randomUUID() + "-" + safeName;
            Path target = tenantDir.resolve(filename);
            Files.write(target, content);

            return target.toString();
        } catch (IOException ex) {
            throw new RuntimeException("Failed to store file: " + ex.getMessage(), ex);
        }
    }

    @Override
    public Resource load(String storagePath) {
        try {
            Path file = Paths.get(storagePath).normalize();
            Resource resource = new UrlResource(file.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new FileNotFoundException(null);
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw new FileNotFoundException(null);
        }
    }

    @Override
    public void delete(String storagePath) {
        try {
            Files.deleteIfExists(Paths.get(storagePath).normalize());
        } catch (IOException ex) {
            // Best-effort delete — log but don't throw.
        }
    }

    // Strips path separators and whitespace so filenames can't traverse directories.
    private String sanitize(String originalFilename) {
        if (originalFilename == null) return "file";
        return originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
}
