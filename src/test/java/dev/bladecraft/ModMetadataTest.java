package dev.bladecraft;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class ModMetadataTest {
    @Test
    void metadataDeclaresClientEntrypoint() throws IOException {
        try (var stream = getClass().getResourceAsStream("/fabric.mod.json")) {
            assertNotNull(stream);
            var json = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(json.contains("\"id\": \"" + BladeCraftClient.MOD_ID + "\""));
            assertTrue(json.contains("\"environment\": \"client\""));
            assertTrue(json.contains(BladeCraftClient.class.getName()));
            assertFalse(json.contains("${version}"));
        }
    }
}
