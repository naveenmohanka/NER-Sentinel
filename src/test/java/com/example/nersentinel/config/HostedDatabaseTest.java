package com.example.nersentinel.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HostedDatabaseTest {
    @Test void separatesCredentialsFromJdbcUrl() {
        var properties = HostedDatabase.properties("postgresql://user:p%40ss%3Aword@db.internal:5432/sentinel");
        assertEquals("jdbc:postgresql://db.internal:5432/sentinel", properties.get("spring.datasource.url"));
        assertEquals("user", properties.get("spring.datasource.username"));
        assertEquals("p@ss:word", properties.get("spring.datasource.password"));
    }

    @Test void rejectsMissingOrMalformedConfigurationWithoutLeakingSecrets() {
        for (String input : new String[]{null, "", "jdbc:h2:mem:test", "postgresql://user:secret@host/db?bad=1"}) {
            var error = assertThrows(IllegalArgumentException.class, () -> HostedDatabase.properties(input));
            assertFalse(error.getMessage().contains("secret"));
        }
    }
}
