package com.example.nersentinel.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.profiles.active=test",
    "spring.datasource.url=jdbc:h2:mem:database-images;DB_CLOSE_DELAY=-1",
    "sentinel.storage.mode=database",
    "sentinel.environment.enabled=false"
})
class DatabaseImageStoreTest {
    @Autowired ImageStore images;
    @Autowired JdbcTemplate jdbc;

    @Test
    void persistsAcrossStoreInstancesAndRemovesInvalidUploads(@TempDir Path directory) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(30, 30, BufferedImage.TYPE_INT_RGB), "png", bytes);
        String key = images.save(new MockMultipartFile("image", bytes.toByteArray()));
        var restarted = new ImageStore(directory.toString(), "database", jdbc);
        try (var files = Files.list(directory)) { assertTrue(files.findAny().isEmpty()); }
        assertEquals(255, restarted.preview(key)[0] & 255);
        String retry = restarted.save(new MockMultipartFile("image", bytes.toByteArray()));
        assertTrue(images.sameContent(key, retry));
        int before = jdbc.queryForObject("SELECT COUNT(*) FROM evidence_images", Integer.class);
        assertThrows(ResponseStatusException.class,
            () -> restarted.save(new MockMultipartFile("image", new byte[]{-1, -40, -1})));
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM evidence_images", Integer.class));
        restarted.remove(key);
        restarted.remove(retry);
        assertThrows(ResponseStatusException.class, () -> images.preview(key));
    }
    @Test
    void migrationPreservesKeysAndRejectsConflicts(@TempDir Path directory) throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB), "png", bytes);
        var files = new ImageStore(directory.toString());
        String key = files.save(new MockMultipartFile("image", bytes.toByteArray()));
        var migration = new EvidenceMigration(jdbc, directory.toString(), "database");
        try {
            migration.migrate(key);
            migration.migrate(key);
            assertArrayEquals(files.preview(key), images.preview(key));
            jdbc.update("UPDATE evidence_images SET image_bytes = ? WHERE image_key = ?", new byte[]{1}, key);
            assertThrows(IllegalStateException.class, () -> migration.migrate(key));
            assertTrue(Files.exists(directory.resolve(key)));
        } finally { images.remove(key); }
    }

}
