package com.example.nersentinel.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ReportPreviewTest {
    @Test
    void returnsBoundedJpegAndRejectsInvalidSources(@TempDir Path directory) throws Exception {
        var store = new ImageStore(directory.toString());
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1800, 100, BufferedImage.TYPE_INT_ARGB), "png", bytes);
        String key = store.save(new MockMultipartFile("image", bytes.toByteArray()));
        var thumbnail = store.preview(key);
        assertEquals(255, thumbnail[0] & 255);
        assertEquals(216, thumbnail[1] & 255);
        assertTrue(ImageIO.read(new ByteArrayInputStream(thumbnail)).getWidth() <= 1200);
        assertThrows(ResponseStatusException.class, () -> store.preview("../" + key));
        store.remove(key);
        assertThrows(ResponseStatusException.class, () -> store.preview(key));
        assertThrows(ResponseStatusException.class,
            () -> store.save(new MockMultipartFile("image", new byte[]{-1, -40, -1})));
    }

    @Test
    void comparesOriginalEvidenceWithoutUsingStorageKeys(@TempDir Path directory) throws Exception {
        var store = new ImageStore(directory.toString());
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB), "png", bytes);
        String first = store.save(new MockMultipartFile("image", bytes.toByteArray()));
        String retry = store.save(new MockMultipartFile("image", bytes.toByteArray()));
        bytes.reset();
        ImageIO.write(new BufferedImage(21, 20, BufferedImage.TYPE_INT_RGB), "png", bytes);
        String different = store.save(new MockMultipartFile("image", bytes.toByteArray()));
        assertTrue(store.sameContent(first, retry));
        assertFalse(store.sameContent(first, different));
        assertFalse(store.sameContent(first, null));
        assertTrue(store.sameContent(null, null));
    }
}
