package com.quamtum.coffeetask.application;

import com.quamtum.coffeetask.domain.Task;
import com.quamtum.coffeetask.domain.TaskRepository;

import java.io.IOException;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class TaskService {
    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    public Task add(String description) throws IOException {
        Task task = new Task(UUID.randomUUID(), description, false, Instant.now());
        repository.save(task);
        return task;
    }

    public List<Task> list() throws IOException {
        return list(TaskFilter.all());
    }

    public List<Task> list(TaskFilter filter) throws IOException {
        return repository.findAll().stream()
                .filter(filter::matches)
                .sorted(Comparator.comparing(Task::completed)
                        .thenComparing(Task::createdAt, Comparator.reverseOrder()))
                .toList();
    }

    public Task complete(String idPrefix) throws IOException {
        Task task = findByPrefix(idPrefix);
        if (task.completed()) {
            throw new IllegalArgumentException("Task is already complete");
        }
        Task completed = task.complete();
        repository.save(completed);
        return completed;
    }

    public void delete(String idPrefix) throws IOException {
        repository.delete(findByPrefix(idPrefix).id());
    }

    private Task findByPrefix(String idPrefix) throws IOException {
        if (idPrefix == null || idPrefix.isBlank()) {
            throw new IllegalArgumentException("Provide a task ID");
        }
        List<Task> matches = repository.findAll().stream()
                .filter(task -> task.id().toString().startsWith(idPrefix.toLowerCase(Locale.ROOT)))
                .toList();
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("No task matches ID: " + idPrefix);
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("Task ID is ambiguous; use more characters");
        }
        return matches.get(0);
    }
}
