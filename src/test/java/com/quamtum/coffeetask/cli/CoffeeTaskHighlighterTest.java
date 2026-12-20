package com.quamtum.coffeetask.cli;

import com.quamtum.coffeetask.cli.config.AppearanceConfig;
import org.junit.jupiter.api.Test;
import org.jline.utils.AttributedString;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoffeeTaskHighlighterTest {
    @Test
    void highlightsKnownAndUnknownCommandsWithoutChangingInput() {
        AppearanceConfig appearance = AppearanceConfig.defaults();
        CoffeeTaskHighlighter highlighter = new CoffeeTaskHighlighter(appearance);

        AttributedString known = highlighter.highlight(null, "list --status open");
        AttributedString unknown = highlighter.highlight(null, "nonsense");

        assertEquals("list --status open", known.toString());
        assertEquals(appearance.commandStyle().getStyle(), known.styleAt(0).getStyle());
        assertEquals(appearance.accentStyle().getStyle(), known.styleAt(5).getStyle());
        assertEquals(appearance.errorStyle().getStyle(), unknown.styleAt(0).getStyle());
    }
}
