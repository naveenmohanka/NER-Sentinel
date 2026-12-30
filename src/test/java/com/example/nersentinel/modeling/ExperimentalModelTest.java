package com.example.nersentinel.modeling;

import com.example.nersentinel.environment.EnvironmentalSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ExperimentalModelTest {
    @TempDir Path directory;

    @Test
    void loadsExportAndRefusesStaleInputs() throws Exception {
        Path file = directory.resolve("model.properties");
        StringBuilder p = new StringBuilder("schema_version=1\nstatus=EXPERIMENTAL\nmodel_version=test\n");
        p.append("features=").append(ExperimentalModel.FEATURES).append("\nintercept=0\n");
        for (int i = 0; i < 4; i++) p.append("weight.").append(i).append("=0\nmean.")
            .append(i).append("=0\nscale.").append(i).append("=1\n");
        Files.writeString(file, p.toString());
        var model = new ExperimentalModel(true, file.toString());
        var fresh = new EnvironmentalSnapshot("test", "FRESH", 1L, 1L, 1.0, 2.0, 3.0, 4.0);
        assertEquals(0.5, model.predict(fresh).orElseThrow(), 0.00001);
        assertTrue(model.predict(fresh.withStatus("CACHED")).isEmpty());
        assertTrue(new ExperimentalModel(false, "").predict(fresh).isEmpty());
    }
}
