package com.devsage.document;

import com.devsage.config.DevSageProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Content-addressed storage for raw uploads, so a retry can re-read the original bytes. */
@Component
public class FileStorage {

    private final Path root;

    public FileStorage(DevSageProperties props) {
        this.root = Path.of(props.storage().path()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create storage directory " + root, e);
        }
    }

    public String save(String sha256, byte[] bytes) {
        Path target = root.resolve(sha256.substring(0, 2)).resolve(sha256);
        try {
            Files.createDirectories(target.getParent());
            if (!Files.exists(target)) {
                Path tmp = Files.createTempFile(target.getParent(), "upload", ".tmp");
                Files.write(tmp, bytes);
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store upload", e);
        }
        return root.relativize(target).toString();
    }

    public byte[] read(String relativePath) throws IOException {
        return Files.readAllBytes(resolve(relativePath));
    }

    public void deleteQuietly(String relativePath) {
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException ignored) {
            // Best effort: an orphaned file is harmless.
        }
    }

    private Path resolve(String relativePath) {
        Path p = root.resolve(relativePath).normalize();
        if (!p.startsWith(root)) throw new IllegalArgumentException("Path escapes storage root");
        return p;
    }
}
