package com.quamtum.coffeetask.cli.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jline.utils.AttributedStyle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AppearanceConfig {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> FIELDS = Set.of(
            "promptLabel", "promptForeground", "promptBackground", "accentColor",
            "commandColor", "successColor", "warningColor", "errorColor", "mutedColor");
    private static final Map<String, Integer> COLORS = Map.ofEntries(
            Map.entry("black", AttributedStyle.BLACK),
            Map.entry("red", AttributedStyle.RED),
            Map.entry("green", AttributedStyle.GREEN),
            Map.entry("yellow", AttributedStyle.YELLOW),
            Map.entry("blue", AttributedStyle.BLUE),
            Map.entry("magenta", AttributedStyle.MAGENTA),
            Map.entry("cyan", AttributedStyle.CYAN),
            Map.entry("white", AttributedStyle.WHITE),
            Map.entry("bright-black", AttributedStyle.BRIGHT | AttributedStyle.BLACK),
            Map.entry("bright-red", AttributedStyle.BRIGHT | AttributedStyle.RED),
            Map.entry("bright-green", AttributedStyle.BRIGHT | AttributedStyle.GREEN),
            Map.entry("bright-yellow", AttributedStyle.BRIGHT | AttributedStyle.YELLOW),
            Map.entry("bright-blue", AttributedStyle.BRIGHT | AttributedStyle.BLUE),
            Map.entry("bright-magenta", AttributedStyle.BRIGHT | AttributedStyle.MAGENTA),
            Map.entry("bright-cyan", AttributedStyle.BRIGHT | AttributedStyle.CYAN),
            Map.entry("bright-white", AttributedStyle.BRIGHT | AttributedStyle.WHITE));

    private final String promptLabel;
    private final String promptForeground;
    private final String promptBackground;
    private final String accentColor;
    private final String commandColor;
    private final String successColor;
    private final String warningColor;
    private final String errorColor;
    private final String mutedColor;

    private AppearanceConfig(
            String promptLabel,
            String promptForeground,
            String promptBackground,
            String accentColor,
            String commandColor,
            String successColor,
            String warningColor,
            String errorColor,
            String mutedColor) {
        this.promptLabel = promptLabel;
        this.promptForeground = promptForeground;
        this.promptBackground = promptBackground;
        this.accentColor = accentColor;
        this.commandColor = commandColor;
        this.successColor = successColor;
        this.warningColor = warningColor;
        this.errorColor = errorColor;
        this.mutedColor = mutedColor;
    }

    public static AppearanceConfig load(Path path) throws IOException {
        if (Files.notExists(path)) {
            return defaults();
        }

        JsonNode root = MAPPER.readTree(path.toFile());
        if (root == null || !root.isObject()) {
            throw new IOException("Appearance config must be a JSON object: " + path);
        }
        Iterator<String> names = root.fieldNames();
        Set<String> unknown = new HashSet<>();
        while (names.hasNext()) {
            String name = names.next();
            if (!FIELDS.contains(name)) {
                unknown.add(name);
            }
        }
        if (!unknown.isEmpty()) {
            throw new IOException("Unknown appearance config field(s): " + String.join(", ", unknown));
        }

        AppearanceConfig defaults = defaults();
        String promptLabel = text(root, "promptLabel", defaults.promptLabel);
        if (promptLabel.chars().anyMatch(Character::isISOControl)) {
            throw new IOException("Appearance config field 'promptLabel' cannot contain control characters");
        }
        return new AppearanceConfig(
                promptLabel,
                color(root, "promptForeground", defaults.promptForeground),
                color(root, "promptBackground", defaults.promptBackground),
                color(root, "accentColor", defaults.accentColor),
                color(root, "commandColor", defaults.commandColor),
                color(root, "successColor", defaults.successColor),
                color(root, "warningColor", defaults.warningColor),
                color(root, "errorColor", defaults.errorColor),
                color(root, "mutedColor", defaults.mutedColor));
    }

    public static AppearanceConfig defaults() {
        return new AppearanceConfig(
                "coffee-task", "#111827", "#F9C74F", "#F9C74F", "#7FDBCA",
                "#A6E3A1", "#F9C74F", "#F38BA8", "#8B949E");
    }

    public String promptLabel() {
        return promptLabel;
    }

    public AttributedStyle promptStyle() {
        return applyBackground(foreground(promptForeground), promptBackground).bold();
    }

    public AttributedStyle accentStyle() {
        return foreground(accentColor).bold();
    }

    public AttributedStyle commandStyle() {
        return foreground(commandColor).bold();
    }

    public AttributedStyle successStyle() {
        return foreground(successColor).bold();
    }

    public AttributedStyle warningStyle() {
        return foreground(warningColor);
    }

    public AttributedStyle errorStyle() {
        return foreground(errorColor).bold();
    }

    public AttributedStyle mutedStyle() {
        return foreground(mutedColor);
    }

    private static String text(JsonNode root, String field, String fallback) throws IOException {
        JsonNode value = root.get(field);
        if (value == null) {
            return fallback;
        }
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new IOException("Appearance config field '" + field + "' must be a non-empty string");
        }
        return value.asText();
    }

    private static String color(JsonNode root, String field, String fallback) throws IOException {
        String value = text(root, field, fallback);
        if (!value.matches("#[0-9a-fA-F]{6}") && !COLORS.containsKey(value.toLowerCase(Locale.ROOT))) {
            throw new IOException("Unsupported color for '" + field + "': " + value);
        }
        return value;
    }

    private AttributedStyle foreground(String color) {
        if (color.startsWith("#")) {
            int rgb = Integer.parseInt(color.substring(1), 16);
            return AttributedStyle.DEFAULT.foregroundRgb(rgb);
        }
        int value = COLORS.get(color.toLowerCase(Locale.ROOT));
        return AttributedStyle.DEFAULT.foreground(value);
    }

    private AttributedStyle applyBackground(AttributedStyle style, String color) {
        if (color.startsWith("#")) {
            return style.backgroundRgb(Integer.parseInt(color.substring(1), 16));
        }
        return style.background(COLORS.get(color.toLowerCase(Locale.ROOT)));
    }
}
