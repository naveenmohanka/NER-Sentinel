package com.example.nersentinel.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "SENTINEL_POSTGRES_TEST", matches = "true")
@SpringBootTest(properties = {
    "spring.profiles.active=test",
    "sentinel.storage.mode=database",
    "sentinel.environment.enabled=false"
})
class PostgresEvidenceTest {
    @Autowired ImageStore images;
    @Autowired JdbcTemplate jdbc;

    @Test
    void storesAndReadsEvidenceThroughPostgres(@TempDir Path directory) throws Exception {
        assertEquals("PostgreSQL", jdbc.execute(
            (org.springframework.jdbc.core.ConnectionCallback<String>) connection ->
                connection.getMetaData().getDatabaseProductName()));
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB), "png", bytes);
        String key = images.save(new MockMultipartFile("image", bytes.toByteArray()));
        try {
            var restarted = new ImageStore(directory.toString(), "database", jdbc);
            assertEquals(255, restarted.preview(key)[0] & 255);
            String retry = restarted.save(new MockMultipartFile("image", bytes.toByteArray()));
            try { assertTrue(images.sameContent(key, retry)); }
            finally { restarted.remove(retry); }
        } finally { images.remove(key); }
    }
}
