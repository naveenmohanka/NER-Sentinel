package com.example.nersentinel.alerts;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PushTargetTest {
    private static final String PROJECT = "ner-sentinel-pilot-test";
    private static final String TOKEN = "fake_registration_address_123456";

    private MockEnvironment rehearsal() {
        var env = new MockEnvironment();
        env.setActiveProfiles("dev");
        return env.withProperty("sentinel.push.rehearsal", "true")
            .withProperty("sentinel.push.rehearsal-token", TOKEN)
            .withProperty("server.address", "127.0.0.1")
            .withProperty("spring.datasource.url", "jdbc:h2:mem:rehearsal_" + "a".repeat(32));
    }

    @Test void productionTargetsTopicAndNoPayloadContainsMessageText() {
        var data = Map.of("alert_id", "fixture");
        var message = PushTarget.from(new MockEnvironment(), "other-project").message(data);
        assertEquals("ner_sentinel_pilot", message.get("topic"));
        assertFalse(message.containsKey("token"));
        assertEquals(data, message.get("data"));
    }

    @Test void rehearsalTargetsOnlyInstallation() {
        var message = PushTarget.from(rehearsal(), PROJECT).message(Map.of("alert_id", "fixture"));
        assertEquals(TOKEN, message.get("token"));
        assertFalse(message.containsKey("topic"));
        assertEquals("com.kiit.nersentinel", ((Map<?, ?>) message.get("android")).get("restricted_package_name"));
    }

    @Test void rehearsalCannotFallBackToBroadcastOrUseProduction() {
        for (String property : new String[]{"sentinel.push.rehearsal-token", "server.address", "spring.datasource.url"}) {
            assertThrows(IllegalStateException.class, () -> PushTarget.from(rehearsal().withProperty(property, ""), PROJECT));
        }
        assertThrows(IllegalStateException.class, () -> PushTarget.from(rehearsal(), "other-project"));
        var unsafe = rehearsal();
        unsafe.setActiveProfiles("dev", "prod");
        assertThrows(IllegalStateException.class, () -> PushTarget.from(unsafe, PROJECT));
        assertThrows(IllegalStateException.class, () -> PushTarget.from(
            rehearsal().withProperty("sentinel.push.rehearsal", "false"), PROJECT));
    }
}
