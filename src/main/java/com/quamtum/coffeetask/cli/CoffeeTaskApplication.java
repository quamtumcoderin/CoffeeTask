package com.quamtum.coffeetask.cli;

import com.quamtum.coffeetask.application.TaskFilter;
import com.quamtum.coffeetask.application.TaskService;
import com.quamtum.coffeetask.cli.config.AppearanceConfig;
import com.quamtum.coffeetask.domain.Task;
import com.quamtum.coffeetask.infrastructure.json.JsonTaskRepository;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;
import org.jline.utils.InfoCmp;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CoffeeTaskApplication {
    private CoffeeTaskApplication() {}

    public static void main(String[] args) throws IOException {
        CliOptions options = parseArgs(args);
        TaskService service = new TaskService(new JsonTaskRepository(options.taskFile()));
        AppearanceConfig appearance = AppearanceConfig.load(options.configFile());
        try (Terminal terminal = TerminalBuilder.builder().system(true).build()) {
            if (options.command().isEmpty()) {
                LineReader reader = LineReaderBuilder.builder()
                        .terminal(terminal)
                        .appName("coffee-task")
                        .completer(new CoffeeTaskCompleter(service))
                        .highlighter(new CoffeeTaskHighlighter(appearance))
                        .build();
                printBanner(terminal, options.taskFile(), options.configFile(), appearance);
                run(reader, terminal, service, appearance);
            } else {
                executeCommand(terminal, service, appearance, String.join(" ", options.command()));
            }
        }
    }

    private static CliOptions parseArgs(String[] args) {
        Path taskFile = Path.of(System.getProperty("user.home"), ".coffeetask", "tasks.json");
        Path configFile = Path.of(System.getProperty("user.home"), ".coffeetask", "config.json");
        List<String> command = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--file") || args[i].equals("--config")) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("Usage: coffee-task [--file <path>] [--config <path>] [command]");
                }
                if (args[i].equals("--file")) {
                    taskFile = Path.of(args[++i]);
                } else {
                    configFile = Path.of(args[++i]);
                }
            } else {
                command.add(args[i]);
            }
        }
        return new CliOptions(taskFile, configFile, List.copyOf(command));
    }

    private static void run(
            LineReader reader, Terminal terminal, TaskService service, AppearanceConfig appearance) throws IOException {
        boolean running = true;
        while (running) {
            try {
                String line = reader.readLine(prompt(appearance));
                running = executeCommand(terminal, service, appearance, line);
            } catch (UserInterruptException ignored) {
                terminal.writer().println();
            } catch (EndOfFileException ignored) {
                running = false;
            } catch (IllegalArgumentException | IOException e) {
                error(terminal, appearance, e.getMessage());
            }
        }
        terminal.writer().println("  See you next time.");
        terminal.flush();
    }

    private static boolean executeCommand(
            Terminal terminal, TaskService service, AppearanceConfig appearance, String line) throws IOException {
        String[] parts = line.trim().split("\\s+", 2);
        String command = parts[0].toLowerCase(Locale.ROOT);
        String argument = parts.length > 1 ? parts[1].trim() : "";
        switch (command) {
            case "add" -> addTask(terminal, service, appearance, argument);
            case "list", "ls" -> listTasks(terminal, service, appearance, argument);
            case "done" -> completeTask(terminal, service, appearance, argument);
            case "delete", "rm" -> deleteTask(terminal, service, appearance, argument);
            case "clear", "cls" -> clearConsole(terminal);
            case "help", "?" -> printHelp(terminal, appearance);
            case "exit", "quit" -> {
                return false;
            }
            case "" -> { }
            default -> error(terminal, appearance, "Unknown command. Type 'help' to see available commands.");
        }
        return true;
    }

    private static void addTask(
            Terminal terminal, TaskService service, AppearanceConfig appearance, String description) throws IOException {
        if (description.isBlank()) {
            throw new IllegalArgumentException("Usage: add <task description>");
        }
        Task task = service.add(unquote(description));
        terminal.writer().println("  " + color("✓", appearance.successStyle()) + " Added " + task.description()
                + " " + color("[" + shortId(task) + "]", appearance.mutedStyle()));
        terminal.flush();
    }

    private static void listTasks(
            Terminal terminal, TaskService service, AppearanceConfig appearance, String arguments) throws IOException {
        List<Task> tasks = service.list(parseTaskFilter(arguments));
        if (tasks.isEmpty()) {
            String message = arguments.isBlank()
                    ? "No tasks yet. Add one with: add <description>"
                    : "No tasks match the selected filters.";
            terminal.writer().println("  " + color(message, appearance.mutedStyle()));
            terminal.flush();
            return;
        }
        terminal.writer().println();
        for (Task task : tasks) {
            String marker = task.completed()
                    ? color("✓", appearance.successStyle())
                    : color("○", appearance.warningStyle());
            String description = task.completed()
                    ? color(task.description(), appearance.mutedStyle()) : task.description();
            terminal.writer().println("  " + marker + "  " + description + "  "
                    + color("[" + shortId(task) + "]", appearance.mutedStyle()));
        }
        terminal.writer().println();
        terminal.writer().println("  " + color(
                tasks.size() + (tasks.size() == 1 ? " task" : " tasks"), appearance.mutedStyle()));
        terminal.flush();
    }

    private static TaskFilter parseTaskFilter(String arguments) {
        List<String> tokens = tokenize(arguments);
        TaskFilter.Status status = TaskFilter.Status.ALL;
        String searchText = "";
        for (int i = 0; i < tokens.size(); i++) {
            switch (tokens.get(i)) {
                case "--status" -> {
                    if (++i >= tokens.size()) {
                        throw new IllegalArgumentException("Usage: list [--status all|open|completed] [--search text]");
                    }
                    try {
                        status = TaskFilter.Status.valueOf(tokens.get(i).toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("Status must be all, open, or completed");
                    }
                }
                case "--search" -> {
                    if (++i >= tokens.size() || tokens.get(i).startsWith("--")) {
                        throw new IllegalArgumentException("Usage: list [--status all|open|completed] [--search text]");
                    }
                    List<String> searchTerms = new ArrayList<>();
                    searchTerms.add(tokens.get(i));
                    while (i + 1 < tokens.size() && !tokens.get(i + 1).startsWith("--")) {
                        searchTerms.add(tokens.get(++i));
                    }
                    searchText = String.join(" ", searchTerms);
                }
                default -> throw new IllegalArgumentException("Usage: list [--status all|open|completed] [--search text]");
            }
        }
        return new TaskFilter(status, searchText);
    }

    private static List<String> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        char quote = 0;
        boolean started = false;
        for (int i = 0; i < input.length(); i++) {
            char current = input.charAt(i);
            if (quote != 0) {
                if (current == quote) {
                    quote = 0;
                } else {
                    token.append(current);
                }
                started = true;
            } else if (current == '"' || current == '\'') {
                quote = current;
                started = true;
            } else if (Character.isWhitespace(current)) {
                if (started) {
                    tokens.add(token.toString());
                    token.setLength(0);
                    started = false;
                }
            } else {
                token.append(current);
                started = true;
            }
        }
        if (quote != 0) {
            throw new IllegalArgumentException("Unclosed quote in list filters");
        }
        if (started) {
            tokens.add(token.toString());
        }
        return tokens;
    }

    private static void clearConsole(Terminal terminal) {
        if (!terminal.puts(InfoCmp.Capability.clear_screen)) {
            terminal.writer().print("\u001B[2J\u001B[H");
        }
        terminal.flush();
    }

    private static void completeTask(
            Terminal terminal, TaskService service, AppearanceConfig appearance, String id) throws IOException {
        Task task = service.complete(id);
        terminal.writer().println("  " + color("✓", appearance.successStyle()) + " Completed " + task.description());
        terminal.flush();
    }

    private static void deleteTask(
            Terminal terminal, TaskService service, AppearanceConfig appearance, String id) throws IOException {
        service.delete(id);
        terminal.writer().println("  " + color("✓", appearance.successStyle()) + " Task deleted.");
        terminal.flush();
    }

    private static void printBanner(
            Terminal terminal, Path taskFile, Path configFile, AppearanceConfig appearance) {
        terminal.writer().println();
        terminal.writer().println("  " + color("COFFEE TASK", appearance.accentStyle()));
        terminal.writer().println("  " + color("Your focused task list · " + taskFile.toAbsolutePath(),
                appearance.mutedStyle()));
        terminal.writer().println("  " + color("Appearance config · " + configFile.toAbsolutePath(),
                appearance.mutedStyle()));
        terminal.writer().println("  " + color("Type 'help' for commands. Ctrl+C to cancel, Ctrl+D to exit.",
                appearance.mutedStyle()));
        terminal.writer().println();
        terminal.flush();
    }

    private static void printHelp(Terminal terminal, AppearanceConfig appearance) {
        terminal.writer().println("  " + color("COMMANDS", appearance.accentStyle()));
        terminal.writer().println("  add <description>  Create a task");
        terminal.writer().println("  list [--status all|open|completed] [--search text]");
        terminal.writer().println("  done <id>           Mark a task complete");
        terminal.writer().println("  delete <id>         Remove a task");
        terminal.writer().println("  clear               Clear the terminal");
        terminal.writer().println("  help                Show this help");
        terminal.writer().println("  exit                Quit");
        terminal.writer().println("  Customize colors in ~/.coffeetask/config.json or pass --config <path>");
        terminal.flush();
    }

    private static String prompt(AppearanceConfig appearance) {
        return new AttributedStringBuilder()
                .style(appearance.promptStyle())
                .append(" " + appearance.promptLabel() + " ")
                .style(appearance.accentStyle())
                .append("❯ ")
                .style(AttributedStyle.DEFAULT)
                .toAnsi();
    }

    private static String color(String text, AttributedStyle style) {
        return new AttributedStringBuilder()
                .style(style)
                .append(text)
                .style(AttributedStyle.DEFAULT)
                .toAnsi();
    }

    private static String shortId(Task task) {
        return task.id().toString().substring(0, 8);
    }

    private static String unquote(String value) {
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private static void error(Terminal terminal, AppearanceConfig appearance, String message) {
        terminal.writer().println("  " + color("✗ " + message, appearance.errorStyle()));
        terminal.flush();
    }

    private record CliOptions(Path taskFile, Path configFile, List<String> command) {}
}
