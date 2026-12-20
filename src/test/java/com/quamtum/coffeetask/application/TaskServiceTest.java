package com.quamtum.coffeetask.application;

import com.quamtum.coffeetask.domain.Task;
import com.quamtum.coffeetask.infrastructure.json.JsonTaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsTasksAndSupportsCompletingAndDeletingByIdPrefix() throws IOException {
        Path file = temporaryDirectory.resolve("nested").resolve("tasks.json");
        TaskService service = new TaskService(new JsonTaskRepository(file));
        Task task = service.add("  Buy coffee  ");

        assertEquals("Buy coffee", task.description());
        assertEquals(task, new JsonTaskRepository(file).findById(task.id()).orElseThrow());
        assertTrue(service.complete(task.id().toString().substring(0, 8)).completed());
        assertThrows(IllegalArgumentException.class, () -> service.complete(task.id().toString()));

        service.delete(task.id().toString().substring(0, 8));
        assertEquals(List.of(), service.list());
    }

    @Test
    void rejectsBlankDescriptionsAndUnknownIds() throws IOException {
        TaskService service = new TaskService(new JsonTaskRepository(temporaryDirectory.resolve("tasks.json")));

        assertThrows(IllegalArgumentException.class, () -> service.add("   "));
        assertThrows(IllegalArgumentException.class, () -> service.complete("missing"));
        assertFalse(service.list().iterator().hasNext());
    }

    @Test
    void listsOpenTasksBeforeCompletedTasks() throws IOException {
        TaskService service = new TaskService(new JsonTaskRepository(temporaryDirectory.resolve("tasks.json")));
        Task completed = service.add("Completed task");
        service.add("Open task");
        service.complete(completed.id().toString());

        assertEquals(List.of("Open task", "Completed task"),
                service.list().stream().map(Task::description).toList());
    }

    @Test
    void filtersByStatusAndCaseInsensitiveDescription() throws IOException {
        TaskService service = new TaskService(new JsonTaskRepository(temporaryDirectory.resolve("tasks.json")));
        Task matching = service.add("Buy COFFEE beans");
        service.add("Read a book");
        service.complete(matching.id().toString());

        assertEquals(List.of("Buy COFFEE beans"), service.list(
                new TaskFilter(TaskFilter.Status.COMPLETED, "coffee")).stream()
                .map(Task::description).toList());
        assertEquals(List.of("Read a book"), service.list(
                new TaskFilter(TaskFilter.Status.OPEN, "")).stream()
                .map(Task::description).toList());
        assertEquals(List.of(), service.list(new TaskFilter(TaskFilter.Status.COMPLETED, "tea")));
    }
}
