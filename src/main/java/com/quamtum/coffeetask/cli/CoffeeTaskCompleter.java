package com.quamtum.coffeetask.cli;

import com.quamtum.coffeetask.application.TaskService;
import com.quamtum.coffeetask.domain.Task;
import org.jline.reader.Candidate;
import org.jline.reader.Completer;
import org.jline.reader.LineReader;
import org.jline.reader.ParsedLine;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class CoffeeTaskCompleter implements Completer {
    private static final Map<String, String> COMMANDS = Map.ofEntries(
            Map.entry("add", "Create a task"),
            Map.entry("list", "Show tasks with optional filters"),
            Map.entry("ls", "Show tasks with optional filters"),
            Map.entry("done", "Complete a task by ID"),
            Map.entry("delete", "Delete a task by ID"),
            Map.entry("rm", "Delete a task by ID"),
            Map.entry("clear", "Clear the terminal"),
            Map.entry("cls", "Clear the terminal"),
            Map.entry("help", "Show available commands"),
            Map.entry("?", "Show available commands"),
            Map.entry("exit", "Quit Coffee Task"),
            Map.entry("quit", "Quit Coffee Task"));
    private static final List<String> LIST_OPTIONS = List.of("--status", "--search");
    private static final List<String> STATUSES = List.of("all", "open", "completed");
    private final TaskService service;

    public CoffeeTaskCompleter(TaskService service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    @Override
    public void complete(LineReader reader, ParsedLine line, List<Candidate> candidates) {
        String word = line.word().toLowerCase(Locale.ROOT);
        if (line.wordIndex() == 0) {
            COMMANDS.forEach((command, description) -> {
                if (command.startsWith(word)) {
                    candidates.add(new Candidate(command, command, "commands", description, null, null, true));
                }
            });
            return;
        }

        List<String> words = line.words();
        if (words.isEmpty()) {
            return;
        }
        String command = words.get(0).toLowerCase(Locale.ROOT);
        if (command.equals("done") || command.equals("delete") || command.equals("rm")) {
            completeTaskIds(reader, word, command.equals("done"), candidates);
            return;
        }
        if (!command.equals("list") && !command.equals("ls")) {
            return;
        }
        String previousWord = line.wordIndex() > 0 && line.wordIndex() - 1 < words.size()
                ? words.get(line.wordIndex() - 1) : "";
        List<String> options = previousWord.equals("--status") ? STATUSES : LIST_OPTIONS;
        options.stream()
                .filter(option -> option.startsWith(word))
                .forEach(option -> candidates.add(new Candidate(option)));
    }

    private void completeTaskIds(
            LineReader reader, String prefix, boolean openOnly, List<Candidate> candidates) {
        try {
            for (Task task : service.list()) {
                if ((!openOnly || !task.completed())
                        && task.id().toString().startsWith(prefix.toLowerCase(Locale.ROOT))) {
                    String shortId = task.id().toString().substring(0, 8);
                    candidates.add(new Candidate(
                            shortId, shortId, "tasks", task.description(), null, null, true));
                }
            }
        } catch (IOException e) {
            reader.printAbove("Task ID completion unavailable: " + e.getMessage());
        }
    }
}
