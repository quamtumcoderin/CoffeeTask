package com.quamtum.coffeetask.cli;

import com.quamtum.coffeetask.application.TaskService;
import com.quamtum.coffeetask.infrastructure.json.JsonTaskRepository;
import org.jline.reader.Candidate;
import org.jline.reader.Parser;
import org.jline.reader.impl.DefaultParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CoffeeTaskCompleterTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void completesCommandsAndListFilterOptions() {
        CoffeeTaskCompleter completer = new CoffeeTaskCompleter(
                new TaskService(new JsonTaskRepository(temporaryDirectory.resolve("tasks.json"))));

        assertTrue(complete(completer, "do").contains("done"));
        assertTrue(complete(completer, "list --status ").containsAll(List.of("all", "open", "completed")));
        assertTrue(complete(completer, "list --s").containsAll(List.of("--status", "--search")));
    }

    @Test
    void completesTaskIdsForActionCommands() throws IOException {
        TaskService service = new TaskService(new JsonTaskRepository(temporaryDirectory.resolve("tasks.json")));
        String id = service.add("Write tests").id().toString();
        CoffeeTaskCompleter completer = new CoffeeTaskCompleter(service);

        assertTrue(complete(completer, "done " + id.substring(0, 3)).contains(id.substring(0, 8)));
        assertTrue(complete(completer, "delete " + id.substring(0, 3)).contains(id.substring(0, 8)));
    }

    private List<String> complete(CoffeeTaskCompleter completer, String input) {
        var parsed = new DefaultParser().parse(input, input.length(), Parser.ParseContext.COMPLETE);
        List<Candidate> candidates = new ArrayList<>();
        completer.complete(null, parsed, candidates);
        return candidates.stream().map(Candidate::value).toList();
    }
}
