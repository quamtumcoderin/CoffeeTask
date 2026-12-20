package com.quamtum.coffeetask.infrastructure.json;

import com.quamtum.coffeetask.domain.Task;
import com.quamtum.coffeetask.domain.TaskRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class JsonTaskRepository implements TaskRepository {
    private static final TypeReference<List<Task>> TASK_LIST = new TypeReference<>() {};

    private final Path file;
    private final ObjectMapper mapper;

    public JsonTaskRepository(Path file) {
        this.file = file.toAbsolutePath().normalize();
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public synchronized List<Task> findAll() throws IOException {
        if (Files.notExists(file)) {
            return List.of();
        }
        List<Task> tasks = mapper.readValue(file.toFile(), TASK_LIST);
        if (tasks == null) {
            throw new IOException("Task file must contain a JSON array: " + file);
        }
        return List.copyOf(tasks);
    }

    @Override
    public synchronized void save(Task task) throws IOException {
        List<Task> tasks = new ArrayList<>(findAll());
        int existing = -1;
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).id().equals(task.id())) {
                existing = i;
                break;
            }
        }
        if (existing < 0) {
            tasks.add(task);
        } else {
            tasks.set(existing, task);
        }
        write(tasks);
    }

    @Override
    public synchronized void delete(UUID id) throws IOException {
        List<Task> tasks = new ArrayList<>(findAll());
        if (tasks.removeIf(task -> task.id().equals(id))) {
            write(tasks);
        }
    }

    private void write(List<Task> tasks) throws IOException {
        Path parent = file.getParent();
        Files.createDirectories(parent);
        String prefix = file.getFileName().toString();
        Path temporary = Files.createTempFile(parent, prefix.length() < 3 ? (prefix + "___").substring(0, 3) : prefix, ".tmp");
        try {
            mapper.writeValue(temporary.toFile(), tasks);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
