package com.quamtum.coffeetask.domain;

import java.time.Instant;
import java.util.UUID;

public record Task(UUID id, String description, boolean completed, Instant createdAt) {
    public Task {
        if (id == null || createdAt == null) {
            throw new IllegalArgumentException("Task id and creation time are required");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Task description cannot be empty");
        }
        description = description.trim();
    }

    public Task complete() {
        return new Task(id, description, true, createdAt);
    }
}
