package com.quamtum.coffeetask.application;

import com.quamtum.coffeetask.domain.Task;

import java.util.Locale;
import java.util.Objects;

public record TaskFilter(Status status, String searchText) {
    public TaskFilter {
        Objects.requireNonNull(status, "status");
        searchText = Objects.requireNonNull(searchText, "searchText").trim().toLowerCase(Locale.ROOT);
    }

    public static TaskFilter all() {
        return new TaskFilter(Status.ALL, "");
    }

    public boolean matches(Task task) {
        boolean statusMatches = switch (status) {
            case ALL -> true;
            case OPEN -> !task.completed();
            case COMPLETED -> task.completed();
        };
        return statusMatches && task.description().toLowerCase(Locale.ROOT).contains(searchText);
    }

    public enum Status {
        ALL,
        OPEN,
        COMPLETED
    }
}
