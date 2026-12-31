package com.example.nersentinel.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.UUID;

@Service
public class ImageStore {
    private final Path directory;
    private final JdbcTemplate database;

    public ImageStore(String directory) {
        this(directory, "filesystem", null);
    }

    @Autowired
    public ImageStore(@Value("${sentinel.upload-dir}") String directory,
                      @Value("${sentinel.storage.mode:filesystem}") String mode, JdbcTemplate jdbc) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        if ("database".equals(mode)) {
            if (jdbc == null) throw new IllegalArgumentException("Database storage requires JDBC");
            this.database = jdbc;
        } else if ("filesystem".equals(mode)) {
            this.database = null;
        } else throw new IllegalArgumentException("Unknown image storage mode");
    }

    public String save(MultipartFile image) {
        if (image == null || image.isEmpty()) return null;
        if (image.getSize() > 10 * 1024 * 1024)
            throw new ResponseStatusException(HttpStatus.valueOf(413), "Image too large");
        try {
            byte[] bytes = image.getBytes();
            boolean jpeg = bytes.length >= 3 && (bytes[0] & 255) == 255 &&
                (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255;
            boolean png = bytes.length >= 8 && (bytes[0] & 255) == 137 &&
                bytes[1] == 80 && bytes[2] == 78 && bytes[3] == 71 &&
                bytes[4] == 13 && bytes[5] == 10 && bytes[6] == 26 && bytes[7] == 10;
            if (!jpeg && !png)
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "JPEG or PNG required");
            String key = UUID.randomUUID() + (jpeg ? ".jpg" : ".png");
            if (database != null) {
                database.update("INSERT INTO evidence_images (image_key, image_bytes, created_at) VALUES (?, ?, ?)",
                    key, bytes, System.currentTimeMillis());
            } else {
                Files.createDirectories(directory);
                Files.write(directory.resolve(key), bytes, StandardOpenOption.CREATE_NEW);
            }
            // Reject corrupt or oversized images before attaching them to a report.
            try { preview(key); }
            catch (RuntimeException invalid) { remove(key); throw invalid; }
            return key;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image storage failed", error);
        }
    }

    /** Return a bounded, metadata-free JPEG. Storage keys come from the report row. */
    public byte[] preview(String key) {
        byte[] original = readOriginal(key);
        try (var stream = new ByteArrayInputStream(original);
             var input = new javax.imageio.stream.MemoryCacheImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException();
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > 32_000_000 ||
                    Math.max(width, height) > 12000) throw new IOException();
                int sample = (Math.max(width, height) + 1199) / 1200;
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(sample, sample, 0, 0);
                var decoded = reader.read(0, params);
                var rgb = new BufferedImage(decoded.getWidth(), decoded.getHeight(), BufferedImage.TYPE_INT_RGB);
                var graphics = rgb.createGraphics();
                try { graphics.drawImage(decoded, 0, 0, java.awt.Color.WHITE, null); }
                finally { graphics.dispose(); }
                var bytes = new ByteArrayOutputStream();
                if (!ImageIO.write(rgb, "jpeg", bytes)) throw new IOException();
                return bytes.toByteArray();
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Cannot preview this image");
        }
    }

    private byte[] readOriginal(String key) {
        if (key == null || !key.matches("[0-9a-f-]{36}[.](jpg|png)"))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image unavailable");
        try {
            byte[] bytes;
            if (database != null) {
                var rows = database.query("SELECT image_bytes FROM evidence_images WHERE image_key = ?",
                    (rs, row) -> rs.getBytes(1), key);
                if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image unavailable");
                bytes = rows.get(0);
            } else {
                Path path = directory.resolve(key);
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image unavailable");
                try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
                    bytes = stream.readNBytes(10 * 1024 * 1024 + 1);
                }
            }
            if (bytes.length > 10 * 1024 * 1024)
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Image too large");
            return bytes;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image read failed", error);
        }
    }

    /** Compare the original bytes when a client retries the same report ID. */
    public boolean sameContent(String first, String second) {
        if (first == null || second == null) return first == null && second == null;
        return Arrays.equals(readOriginal(first), readOriginal(second));
    }

    public void remove(String key) {
        if (key == null || !key.matches("[0-9a-f-]{36}[.](jpg|png)")) return;
        if (database != null) {
            database.update("DELETE FROM evidence_images WHERE image_key = ?", key);
            return;
        }
        try { Files.deleteIfExists(directory.resolve(key)); }
        catch (IOException ignored) { /* A storage cleanup job can reclaim orphaned files. */ }
    }
}
