package com.quamtum.coffeetask.cli.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppearanceConfigTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void usesDefaultsWhenConfigFileDoesNotExist() throws IOException {
        AppearanceConfig appearance = AppearanceConfig.load(temporaryDirectory.resolve("missing.json"));

        assertEquals("coffee-task", appearance.promptLabel());
    }

    @Test
    void loadsCustomPromptAndColors() throws IOException {
        Path file = temporaryDirectory.resolve("config.json");
        Files.writeString(file, """
                {
                  "promptLabel": "workbench",
                  "accentColor": "#123456",
                  "successColor": "bright-green"
                }
                """);

        AppearanceConfig appearance = AppearanceConfig.load(file);

        assertEquals("workbench", appearance.promptLabel());
        assertNotEquals(AppearanceConfig.defaults().accentStyle().getStyle(),
                appearance.accentStyle().getStyle());
    }

    @Test
    void rejectsUnknownFieldsAndInvalidColors() throws IOException {
        Path file = temporaryDirectory.resolve("config.json");
        Files.writeString(file, "{\"unexpected\": true}");
        assertThrows(IOException.class, () -> AppearanceConfig.load(file));

        Files.writeString(file, "{\"accentColor\": \"ultraviolet\"}");
        assertThrows(IOException.class, () -> AppearanceConfig.load(file));
    }
}
