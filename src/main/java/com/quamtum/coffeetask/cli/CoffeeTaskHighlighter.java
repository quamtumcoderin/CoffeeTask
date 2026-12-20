package com.quamtum.coffeetask.cli;

import com.quamtum.coffeetask.cli.config.AppearanceConfig;
import org.jline.reader.Highlighter;
import org.jline.reader.LineReader;
import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CoffeeTaskHighlighter implements Highlighter {
    private static final Set<String> COMMANDS = Set.of(
            "add", "list", "ls", "done", "delete", "rm", "clear", "cls", "help", "?", "exit", "quit");

    private final AppearanceConfig appearance;
    private Pattern errorPattern;
    private int errorIndex = -1;

    public CoffeeTaskHighlighter(AppearanceConfig appearance) {
        this.appearance = appearance;
    }

    @Override
    public AttributedString highlight(LineReader reader, String buffer) {
        if (buffer.isEmpty()) {
            return new AttributedString(buffer);
        }
        int commandEnd = 0;
        while (commandEnd < buffer.length() && !Character.isWhitespace(buffer.charAt(commandEnd))) {
            commandEnd++;
        }
        String command = buffer.substring(0, commandEnd).toLowerCase(Locale.ROOT);
        AttributedStringBuilder highlighted = new AttributedStringBuilder();
        AttributedStyle commandStyle = COMMANDS.contains(command)
                ? appearance.commandStyle() : appearance.errorStyle();
        if (hasParserError(buffer.substring(0, commandEnd), 0, commandEnd)) {
            commandStyle = appearance.errorStyle();
        }
        highlighted.style(commandStyle).append(buffer, 0, commandEnd);

        int cursor = commandEnd;
        while (cursor < buffer.length()) {
            if (Character.isWhitespace(buffer.charAt(cursor))) {
                int start = cursor++;
                while (cursor < buffer.length() && Character.isWhitespace(buffer.charAt(cursor))) {
                    cursor++;
                }
                highlighted.style(AttributedStyle.DEFAULT).append(buffer, start, cursor);
                continue;
            }
            int start = cursor++;
            while (cursor < buffer.length() && !Character.isWhitespace(buffer.charAt(cursor))) {
                cursor++;
            }
            String token = buffer.substring(start, cursor);
            AttributedStyle tokenStyle = command.equals("list") || command.equals("ls")
                    ? (token.startsWith("--") ? appearance.accentStyle() : AttributedStyle.DEFAULT)
                    : AttributedStyle.DEFAULT;
            if (hasParserError(token, start, cursor)) {
                tokenStyle = appearance.errorStyle();
            }
            highlighted.style(tokenStyle).append(token);
        }
        return highlighted.toAttributedString();
    }

    @Override
    public void setErrorPattern(Pattern errorPattern) {
        this.errorPattern = errorPattern;
    }

    @Override
    public void setErrorIndex(int errorIndex) {
        this.errorIndex = errorIndex;
    }

    private boolean hasParserError(String text, int start, int end) {
        if (errorIndex >= start && errorIndex < end) {
            return true;
        }
        if (errorPattern == null) {
            return false;
        }
        Matcher matcher = errorPattern.matcher(text);
        return matcher.find();
    }
}
