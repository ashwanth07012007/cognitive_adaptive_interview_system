package com.cognitiveinterviewer.execution.runner;

import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.List;

@Component
public class JavaCompilerRunner {

    private static final long COMPILE_TIMEOUT_SECONDS = 10;
    private static final int MAX_OUTPUT_BYTES = 64 * 1024;

    public CompilationResult compile(
            Path workspace,
            String sourceCode
    ) throws IOException, InterruptedException {

        Path sourceFile = workspace.resolve("Main.java");
        Files.writeString(
                sourceFile,
                sourceCode,
                StandardCharsets.UTF_8
        );
        return compileFiles(workspace, List.of(sourceFile));
    }

    public CompilationResult compileMethod(
            Path workspace,
            String sourceCode,
            String requiredClassName,
            String harnessSource
    ) throws IOException, InterruptedException {
        if (requiredClassName == null
                || !requiredClassName.matches("[A-Za-z_$][A-Za-z0-9_$]*")
                || "Main".equals(requiredClassName)) {
            throw new IllegalArgumentException("Invalid method question class name");
        }

        Path candidateFile = workspace.resolve(requiredClassName + ".java");
        Path harnessFile = workspace.resolve("Main.java");
        Files.writeString(candidateFile, sourceCode, StandardCharsets.UTF_8);
        Files.writeString(harnessFile, harnessSource, StandardCharsets.UTF_8);
        return compileFiles(workspace, List.of(candidateFile, harnessFile));
    }

    private CompilationResult compileFiles(
            Path workspace,
            List<Path> sourceFiles
    ) throws IOException, InterruptedException {
        List<String> command = new java.util.ArrayList<>(List.of(
                "javac",
                "-proc:none",
                "-implicit:none",
                "-d",
                workspace.toAbsolutePath().toString()
        ));
        sourceFiles.stream()
                .map(path -> path.toAbsolutePath().toString())
                .forEach(command::add);
        ProcessBuilder processBuilder = new ProcessBuilder(
                command
        );

        processBuilder.directory(workspace.toFile());
        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();

        // Read compiler output asynchronously to prevent stream blocking.
        CompletableFuture<String> outputFuture =
                CompletableFuture.supplyAsync(
                        () -> readLimitedOutput(process.getInputStream())
                );

        boolean completed = process.waitFor(
                COMPILE_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
        );

        if (!completed) {
            terminateProcessTree(process);

            return new CompilationResult(
                    false,
                    true,
                    getOutput(outputFuture)
            );
        }

        String output = getOutput(outputFuture);

        return new CompilationResult(
                process.exitValue() == 0,
                false,
                output
        );
    }

    private String readLimitedOutput(InputStream inputStream) {

        try (inputStream;
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            byte[] buffer = new byte[4096];
            int bytesRead;
            int totalBytes = 0;

            while ((bytesRead = inputStream.read(buffer)) != -1) {

                int remaining = MAX_OUTPUT_BYTES - totalBytes;

                if (remaining > 0) {
                    int bytesToStore = Math.min(bytesRead, remaining);

                    output.write(buffer, 0, bytesToStore);
                    totalBytes += bytesToStore;
                }
            }

            return output.toString(StandardCharsets.UTF_8);

        } catch (IOException exception) {
            return "Unable to read compiler output: "
                    + exception.getMessage();
        }
    }

    private String getOutput(
            CompletableFuture<String> outputFuture
    ) throws InterruptedException {

        try {
            return outputFuture.get(2, TimeUnit.SECONDS);

        } catch (ExecutionException | java.util.concurrent.TimeoutException e) {
            return "Unable to retrieve compiler output.";
        }
    }

    private void terminateProcessTree(Process process) {

        process.descendants().forEach(ProcessHandle::destroyForcibly);

        process.destroyForcibly();
    }

    public record CompilationResult(
            boolean successful,
            boolean timedOut,
            String output
    ) {
    }
}