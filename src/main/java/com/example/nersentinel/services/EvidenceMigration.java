package com.example.nersentinel.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/** Copy referenced legacy evidence without deleting the source files. */
@Component
@ConditionalOnProperty(name = "sentinel.storage.migrate-files", havingValue = "true")
public class EvidenceMigration implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final ImageStore files;

    public EvidenceMigration(JdbcTemplate jdbc, @Value("${sentinel.upload-dir}") String directory,
                             @Value("${sentinel.storage.mode:filesystem}") String mode) {
        if (!"database".equals(mode))
            throw new IllegalStateException("Evidence migration requires database storage mode");
        this.jdbc = jdbc;
        this.files = new ImageStore(directory);
    }

    @Override
    public void run(ApplicationArguments args) {
        var keys = jdbc.queryForList(
            "SELECT DISTINCT image_key FROM field_reports WHERE image_key IS NOT NULL", String.class);
        for (String key : keys) migrate(key);
    }

    void migrate(String key) {
        byte[] original = files.readOriginal(key);
        files.preview(key);
        var existing = jdbc.query("SELECT image_bytes FROM evidence_images WHERE image_key = ?",
            (rs, row) -> rs.getBytes(1), key);
        if (existing.isEmpty()) {
            jdbc.update("INSERT INTO evidence_images (image_key, image_bytes, created_at) VALUES (?, ?, ?)",
                key, original, System.currentTimeMillis());
        } else if (!Arrays.equals(original, existing.get(0))) {
            throw new IllegalStateException("Evidence migration found conflicting content for " + key);
        }
    }
}
