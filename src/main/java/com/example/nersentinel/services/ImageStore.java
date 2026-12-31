package com.example.nersentinel.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.UUID;

@Service
public class ImageStore {
    private final Path directory;

    public ImageStore(@Value("${sentinel.upload-dir}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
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
            Files.createDirectories(directory);
            Files.write(directory.resolve(key), bytes, StandardOpenOption.CREATE_NEW);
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
        if (key == null || !key.matches("[0-9a-f-]{36}[.](jpg|png)"))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image unavailable");
        Path path = directory.resolve(key);
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image unavailable");
        try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS);
             var input = new javax.imageio.stream.MemoryCacheImageInputStream(stream)) {
            if (Files.size(path) > 10 * 1024 * 1024) throw new IOException();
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

    /** Compare the original bytes when a client retries the same report ID. */
    public boolean sameContent(String first, String second) {
        if (first == null || second == null) return first == null && second == null;
        if (!first.matches("[0-9a-f-]{36}[.](jpg|png)") ||
            !second.matches("[0-9a-f-]{36}[.](jpg|png)"))
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid stored image key");
        Path a = directory.resolve(first), b = directory.resolve(second);
        if (!Files.isRegularFile(a, LinkOption.NOFOLLOW_LINKS) ||
            !Files.isRegularFile(b, LinkOption.NOFOLLOW_LINKS))
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Stored image unavailable");
        try { return Files.mismatch(a, b) == -1; }
        catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image comparison failed", error);
        }
    }

    public void remove(String key) {
        if (key == null) return;
        try { Files.deleteIfExists(directory.resolve(key)); }
        catch (IOException ignored) { /* A storage cleanup job can reclaim orphaned files. */ }
    }
}
