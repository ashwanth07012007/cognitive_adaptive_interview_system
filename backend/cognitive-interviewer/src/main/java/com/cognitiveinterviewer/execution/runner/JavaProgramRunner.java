package com.cognitiveinterviewer.execution.runner;

import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class JavaProgramRunner {

    private static final long EXECUTION_TIMEOUT_SECONDS = 3;
    private static final int MAX_OUTPUT_BYTES = 64 * 1024;

    public ProgramExecutionResult execute(
            Path workspace,
            String inputData
    ) throws IOException, InterruptedException {

        ProcessBuilder processBuilder = new ProcessBuilder(
                "java",
                "-Xms16m",
                "-Xmx128m",
                "-XX:ActiveProcessorCount=1",
                "-cp",
                workspace.toAbsolutePath().toString(),
                "Main"
        );

        processBuilder.directory(workspace.toFile());

        Process process = processBuilder.start();

        long startTime = System.nanoTime();

        // Read stdout and stderr concurrently.
        CompletableFuture<StreamCapture> stdoutFuture =
                captureStream(process.getInputStream(), process);

        CompletableFuture<StreamCapture> stderrFuture =
                captureStream(process.getErrorStream(), process);

        // Write input concurrently so a full output pipe cannot
        // deadlock the thread that is supplying standard input.
        CompletableFuture<Void> inputFuture =
                CompletableFuture.runAsync(() -> {
                    try (var output = process.getOutputStream()) {
                        output.write(inputData.getBytes(StandardCharsets.UTF_8));
                        output.flush();
                    } catch (IOException ignored) {
                        // The program may exit before consuming all input.
                    }
                });

        boolean completed = process.waitFor(
                EXECUTION_TIMEOUT_SECONDS,
                TimeUnit.SECONDS
        );

        boolean timedOut = !completed;

        if (timedOut) {
            terminateProcessTree(process);
        }

        StreamCapture stdout = getCapture(stdoutFuture);
        StreamCapture stderr = getCapture(stderrFuture);

        // Ensure the input writer has finished or the process has closed its pipe.
        try {
            inputFuture.get(2, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException ignored) {
            process.getOutputStream().close();
        }

        long executionTimeMs = TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startTime
        );

        boolean outputLimitExceeded =
                stdout.limitExceeded() || stderr.limitExceeded();

        int exitCode = process.isAlive() ? -1 : process.exitValue();

        return new ProgramExecutionResult(
                exitCode,
                timedOut,
                outputLimitExceeded,
                stdout.output(),
                stderr.output(),
                executionTimeMs
        );
    }

    private CompletableFuture<StreamCapture> captureStream(
            InputStream inputStream,
            Process process
    ) {
        return CompletableFuture.supplyAsync(() -> {

            try (inputStream;
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {

                byte[] buffer = new byte[4096];
                int bytesRead;
                int totalBytes = 0;
                boolean limitExceeded = false;

                while ((bytesRead = inputStream.read(buffer)) != -1) {

                    int remaining = MAX_OUTPUT_BYTES - totalBytes;

                    if (remaining > 0) {
                        int bytesToStore = Math.min(bytesRead, remaining);

                        output.write(buffer, 0, bytesToStore);
                        totalBytes += bytesToStore;
                    }

                    if (bytesRead > remaining && !limitExceeded) {
                        limitExceeded = true;
                        terminateProcessTree(process);
                    }
                }

                return new StreamCapture(
                        output.toString(StandardCharsets.UTF_8),
                        limitExceeded
                );

            } catch (IOException exception) {
                return new StreamCapture(
                        "Unable to capture process output: "
                                + exception.getMessage(),
                        false
                );
            }
        });
    }

    private StreamCapture getCapture(
            CompletableFuture<StreamCapture> future
    ) throws InterruptedException {

        try {
            return future.get(2, TimeUnit.SECONDS);

        } catch (ExecutionException | TimeoutException exception) {
            return new StreamCapture(
                    "Unable to retrieve process output.",
                    false
            );
        }
    }

    private void terminateProcessTree(Process process) {

        process.descendants().forEach(ProcessHandle::destroyForcibly);

        process.destroyForcibly();
    }

    private record StreamCapture(
            String output,
            boolean limitExceeded
    ) {
    }

    public record ProgramExecutionResult(
            int exitCode,
            boolean timedOut,
            boolean outputLimitExceeded,
            String standardOutput,
            String standardError,
            long executionTimeMs
    ) {
    }
}