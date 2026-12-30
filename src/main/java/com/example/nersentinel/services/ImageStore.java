package com.example.nersentinel.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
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
            return key;
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Image storage failed", error);
        }
    }

    public void remove(String key) {
        if (key == null) return;
        try { Files.deleteIfExists(directory.resolve(key)); }
        catch (IOException ignored) { /* A storage cleanup job can reclaim orphaned files. */ }
    }
}
