package com.cognitiveinterviewer.execution.runner;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

@Component
public class JavaWorkspaceManager {

    private static final String WORKSPACE_PREFIX =
            "cognitive-interviewer-";

    public Path createWorkspace() throws IOException {

        Path tempDirectory = Path.of(
                System.getProperty("java.io.tmpdir")
        );

        return Files.createTempDirectory(
                tempDirectory,
                WORKSPACE_PREFIX + UUID.randomUUID() + "-"
        );
    }

    public void deleteWorkspace(Path workspace) throws IOException {

        if (workspace == null || !Files.exists(workspace)) {
            return;
        }

        try (Stream<Path> paths = Files.walk(workspace)) {

            paths.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException exception) {
                            throw new WorkspaceCleanupException(exception);
                        }
                    });
        }
    }

    private static class WorkspaceCleanupException
            extends RuntimeException {

        public WorkspaceCleanupException(Throwable cause) {
            super(cause);
        }
    }
}