package com.quamtum.coffeetask.cli;

import com.quamtum.coffeetask.application.TaskService;
import com.quamtum.coffeetask.application.TaskFilter;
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
    private static final String RESET = "\u001B[0m";
    private static final String MUTED = "\u001B[90m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";

    private CoffeeTaskApplication() {}

    public static void main(String[] args) throws IOException {
        CliOptions options = parseArgs(args);
        TaskService service = new TaskService(new JsonTaskRepository(options.taskFile()));
        try (Terminal terminal = TerminalBuilder.builder().system(true).build()) {
            if (options.command().isEmpty()) {
                LineReader reader = LineReaderBuilder.builder().terminal(terminal).build();
                printBanner(terminal, options.taskFile());
                run(reader, terminal, service);
            } else {
                executeCommand(terminal, service, String.join(" ", options.command()));
            }
        }
    }

    private static CliOptions parseArgs(String[] args) {
        Path taskFile = Path.of(System.getProperty("user.home"), ".coffeetask", "tasks.json");
        List<String> command = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--file")) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("Usage: coffee-task [--file <path>] [command]");
                }
                taskFile = Path.of(args[++i]);
            } else {
                command.add(args[i]);
            }
        }
        return new CliOptions(taskFile, List.copyOf(command));
    }

    private static void run(LineReader reader, Terminal terminal, TaskService service) throws IOException {
        boolean running = true;
        while (running) {
            try {
                String line = reader.readLine(prompt());
                running = executeCommand(terminal, service, line);
            } catch (UserInterruptException ignored) {
                terminal.writer().println();
            } catch (EndOfFileException ignored) {
                running = false;
            } catch (IllegalArgumentException | IOException e) {
                error(terminal, e.getMessage());
            }
        }
        terminal.writer().println("  See you next time.");
        terminal.flush();
    }

    private static boolean executeCommand(Terminal terminal, TaskService service, String line) throws IOException {
        String[] parts = line.trim().split("\\s+", 2);
        String command = parts[0].toLowerCase(Locale.ROOT);
        String argument = parts.length > 1 ? parts[1].trim() : "";
        switch (command) {
            case "add" -> addTask(terminal, service, argument);
            case "list", "ls" -> listTasks(terminal, service, argument);
            case "done" -> completeTask(terminal, service, argument);
            case "delete", "rm" -> deleteTask(terminal, service, argument);
            case "clear", "cls" -> clearConsole(terminal);
            case "help", "?" -> printHelp(terminal);
            case "exit", "quit" -> {
                return false;
            }
            case "" -> { }
            default -> error(terminal, "Unknown command. Type 'help' to see available commands.");
        }
        return true;
    }

    private static void addTask(Terminal terminal, TaskService service, String description) throws IOException {
        if (description.isBlank()) {
            throw new IllegalArgumentException("Usage: add <task description>");
        }
        Task task = service.add(unquote(description));
        terminal.writer().println("  " + GREEN + "✓" + RESET + " Added " + task.description()
                + " " + MUTED + "[" + shortId(task) + "]" + RESET);
        terminal.flush();
    }

    private static void listTasks(Terminal terminal, TaskService service, String arguments) throws IOException {
        List<Task> tasks = service.list(parseTaskFilter(arguments));
        if (tasks.isEmpty()) {
            String message = arguments.isBlank()
                    ? "No tasks yet. Add one with: add <description>"
                    : "No tasks match the selected filters.";
            terminal.writer().println("  " + MUTED + message + RESET);
            terminal.flush();
            return;
        }
        terminal.writer().println();
        for (Task task : tasks) {
            String marker = task.completed() ? GREEN + "✓" + RESET : YELLOW + "○" + RESET;
            String description = task.completed() ? MUTED + task.description() + RESET : task.description();
            terminal.writer().println("  " + marker + "  " + description + "  "
                    + MUTED + "[" + shortId(task) + "]" + RESET);
        }
        terminal.writer().println();
        terminal.writer().println("  " + MUTED + tasks.size() + (tasks.size() == 1 ? " task" : " tasks") + RESET);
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

    private static void completeTask(Terminal terminal, TaskService service, String id) throws IOException {
        Task task = service.complete(id);
        terminal.writer().println("  " + GREEN + "✓" + RESET + " Completed " + task.description());
        terminal.flush();
    }

    private static void deleteTask(Terminal terminal, TaskService service, String id) throws IOException {
        service.delete(id);
        terminal.writer().println("  " + GREEN + "✓" + RESET + " Task deleted.");
        terminal.flush();
    }

    private static void printBanner(Terminal terminal, Path taskFile) {
        terminal.writer().println();
        terminal.writer().println("  " + style("COFFEE TASK", AttributedStyle.MAGENTA));
        terminal.writer().println("  " + MUTED + "Your focused task list · " + taskFile.toAbsolutePath() + RESET);
        terminal.writer().println("  " + MUTED + "Type 'help' for commands. Ctrl+C to cancel, Ctrl+D to exit." + RESET);
        terminal.writer().println();
        terminal.flush();
    }

    private static void printHelp(Terminal terminal) {
        terminal.writer().println("  " + style("COMMANDS", AttributedStyle.CYAN));
        terminal.writer().println("  add <description>  Create a task");
        terminal.writer().println("  list [--status all|open|completed] [--search text]");
        terminal.writer().println("  done <id>           Mark a task complete");
        terminal.writer().println("  delete <id>         Remove a task");
        terminal.writer().println("  clear               Clear the terminal");
        terminal.writer().println("  help                Show this help");
        terminal.writer().println("  exit                Quit");
        terminal.flush();
    }

    private static String prompt() {
        return new AttributedStringBuilder()
                .style(AttributedStyle.DEFAULT.foreground(AttributedStyle.BLACK)
                        .background(AttributedStyle.YELLOW).bold())
                .append(" coffee-task ")
                .style(AttributedStyle.DEFAULT.foreground(AttributedStyle.YELLOW).bold())
                .append("❯ ")
                .style(AttributedStyle.DEFAULT)
                .toAnsi();
    }

    private static String style(String text, int color) {
        return new AttributedStringBuilder()
                .style(AttributedStyle.DEFAULT.foreground(color).bold())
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

    private static void error(Terminal terminal, String message) {
        terminal.writer().println("  " + "\u001B[31m" + "✗ " + message + RESET);
        terminal.flush();
    }

    private record CliOptions(Path taskFile, List<String> command) {}
}
