package com.quamtum.coffeetask.domain;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository {
    List<Task> findAll() throws IOException;

    default Optional<Task> findById(UUID id) throws IOException {
        return findAll().stream().filter(task -> task.id().equals(id)).findFirst();
    }

    void save(Task task) throws IOException;

    void delete(UUID id) throws IOException;
}
