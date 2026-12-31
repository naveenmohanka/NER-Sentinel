package com.example.nersentinel.modeling;

import com.example.nersentinel.environment.EnvironmentalSnapshot;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.OptionalDouble;

/** Optional logistic model. Its output is for research review only. */
@Service
public class ExperimentalModel {
    public static final String FEATURES =
        "liquid_24h_mm,liquid_72h_mm,forecast_liquid_24h_mm,elevation_m";
    private final double[] weights = new double[4];
    private final double[] means = new double[4];
    private final double[] scales = new double[4];
    private double intercept;
    private String version;

    public ExperimentalModel(@Value("${sentinel.model.experimental-enabled:false}") boolean enabled,
                             @Value("${sentinel.model.path:}") String path) {
        if (!enabled) return;
        if (path.isBlank()) throw new IllegalStateException("Experimental model path required");
        Properties p = new Properties();
        try (var in = Files.newInputStream(Path.of(path))) {
            p.load(in);
            if (!"1".equals(p.getProperty("schema_version")) || !FEATURES.equals(p.getProperty("features")) ||
                !"EXPERIMENTAL".equals(p.getProperty("status")))
                throw new IllegalArgumentException("Unsupported model schema");
            version = p.getProperty("model_version");
            if (version == null || version.isBlank()) throw new IllegalArgumentException("Missing model version");
            intercept = number(p, "intercept");
            for (int i = 0; i < 4; i++) {
                weights[i] = number(p, "weight." + i);
                means[i] = number(p, "mean." + i);
                scales[i] = number(p, "scale." + i);
                if (scales[i] <= 0) throw new IllegalArgumentException("Invalid feature scale");
            }
        } catch (IOException | RuntimeException error) {
            throw new IllegalStateException("Cannot load experimental model", error);
        }
    }

    private static double number(Properties p, String key) {
        double n = Double.parseDouble(p.getProperty(key));
        if (!Double.isFinite(n)) throw new IllegalArgumentException("Invalid model parameter");
        return n;
    }

    public String version() { return version; }

    public OptionalDouble predict(EnvironmentalSnapshot s) {
        if (version == null || s == null || !s.usable()) return OptionalDouble.empty();
        double[] x = {s.liquid_24h_mm(), s.liquid_72h_mm(), s.forecast_liquid_24h_mm(), s.elevation_m()};
        double z = intercept;
        for (int i = 0; i < x.length; i++) z += weights[i] * ((x[i] - means[i]) / scales[i]);
        if (!Double.isFinite(z)) return OptionalDouble.empty();
        double exp = Math.exp(-Math.abs(z));
        return OptionalDouble.of(z >= 0 ? 1 / (1 + exp) : exp / (1 + exp));
    }
}
