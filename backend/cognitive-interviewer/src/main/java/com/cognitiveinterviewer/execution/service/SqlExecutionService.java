package com.cognitiveinterviewer.execution.service;

import com.cognitiveinterviewer.execution.dto.CodeExecutionResponse;
import com.cognitiveinterviewer.execution.dto.ExecutionStatus;
import com.cognitiveinterviewer.execution.dto.TestCaseExecutionResult;
import com.cognitiveinterviewer.execution.entity.ExecutionAttempt;
import com.cognitiveinterviewer.execution.repository.ExecutionAttemptRepository;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;
import com.cognitiveinterviewer.testcase.repository.QuestionTestCaseRepository;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SqlExecutionService {

    private final InterviewSessionRepository sessionRepository;
    private final QuestionTestCaseRepository testCaseRepository;
    private final ExecutionAttemptRepository attemptRepository;
    private final SessionQuestionMetricsRepository metricsRepository;

    public SqlExecutionService(
            InterviewSessionRepository sessionRepository,
            QuestionTestCaseRepository testCaseRepository,
            ExecutionAttemptRepository attemptRepository,
            SessionQuestionMetricsRepository metricsRepository
    ) {
        this.sessionRepository = sessionRepository;
        this.testCaseRepository = testCaseRepository;
        this.attemptRepository = attemptRepository;
        this.metricsRepository = metricsRepository;
    }

    public CodeExecutionResponse execute(
            Long sessionId,
            Long sessionQuestionId,
            String candidateEmail,
            String query
    ) {
        InterviewSession session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, candidateEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Interview session not found"));
        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Interview session is not in progress");
        }
        if (session.getExpiresAt() != null
                && LocalDateTime.now().isAfter(session.getExpiresAt())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Interview time has expired");
        }

        SessionQuestion sessionQuestion = session.getSessionQuestions().stream()
                .filter(item -> item.getId().equals(sessionQuestionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Question not found in this interview"));

        if (sessionQuestion.getQuestion().getCategory()
                != com.cognitiveinterviewer.question.entity.Category.SQL) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "This question does not use SQL execution");
        }

        String normalizedQuery = query == null ? "" : query.strip();
        if (normalizedQuery.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "SQL query cannot be empty");
        }
        String lower = normalizedQuery.toLowerCase();
        if (!lower.startsWith("select")
                && !lower.startsWith("with")
                && !lower.startsWith("values")) {
            return persistAndReturn(
                    sessionQuestion,
                    new CodeExecutionResponse(
                            ExecutionStatus.RUNTIME_ERROR,
                            0,
                            testCaseRepository.findByQuestion_IdAndActiveTrueOrderBySequenceOrderAsc(
                                    sessionQuestion.getQuestion().getId()).size(),
                            0,
                            "Only read-only SELECT, WITH, or VALUES statements are allowed.",
                            List.of()
                    )
            );
        }

        List<QuestionTestCase> testCases =
                testCaseRepository.findByQuestion_IdAndActiveTrueOrderBySequenceOrderAsc(
                        sessionQuestion.getQuestion().getId());
        if (testCases.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "No active SQL test cases are configured");
        }

        long started = System.nanoTime();
        int passed = 0;
        boolean runtimeError = false;
        List<TestCaseExecutionResult> publicResults = new ArrayList<>();

        for (QuestionTestCase testCase : testCases) {
            try (Connection connection = DriverManager.getConnection(
                    "jdbc:h2:mem:" + UUID.randomUUID(),
                    "sa",
                    ""
            )) {
                executeScript(connection,
                        sessionQuestion.getQuestion().getSqlMetadata());
                executeScript(connection, testCase.getInputData());

                try (Statement statement = connection.createStatement()) {
                    statement.setQueryTimeout(5);
                    try (ResultSet resultSet = statement.executeQuery(normalizedQuery)) {
                        String actual = resultSetToTabSeparated(resultSet);
                        boolean currentPassed = normalize(actual)
                                .equals(normalize(testCase.getExpectedOutput()));
                        if (currentPassed) {
                            passed++;
                        }
                        if (testCase.getVisibility() == TestCaseVisibility.PUBLIC) {
                            publicResults.add(new TestCaseExecutionResult(
                                    testCase.getSequenceOrder(),
                                    TestCaseVisibility.PUBLIC,
                                    currentPassed,
                                    testCase.getInputData(),
                                    testCase.getExpectedOutput(),
                                    actual
                            ));
                        }
                    }
                }
            } catch (SQLException exception) {
                runtimeError = true;
            }
        }

        long elapsed = (System.nanoTime() - started) / 1_000_000;
        ExecutionStatus status = runtimeError
                ? ExecutionStatus.RUNTIME_ERROR
                : passed == testCases.size()
                ? ExecutionStatus.ACCEPTED
                : ExecutionStatus.WRONG_ANSWER;

        return persistAndReturn(
                sessionQuestion,
                new CodeExecutionResponse(
                        status,
                        passed,
                        testCases.size(),
                        elapsed,
                        runtimeError ? "SQL execution failed for one or more test cases." : null,
                        publicResults
                )
        );
    }

    private CodeExecutionResponse persistAndReturn(
            SessionQuestion sessionQuestion,
            CodeExecutionResponse response
    ) {
        ExecutionAttempt attempt = new ExecutionAttempt();
        attempt.setSessionQuestion(sessionQuestion);
        attempt.setStatus(response.status());
        attempt.setPassedTestCases(response.passedTestCases());
        attempt.setTotalTestCases(response.totalTestCases());
        attempt.setExecutionTimeMs(response.executionTimeMs());
        attemptRepository.save(attempt);

        SessionQuestionMetrics metrics = metricsRepository
                .findBySessionQuestion_Id(sessionQuestion.getId())
                .orElseGet(() -> {
                    SessionQuestionMetrics created = new SessionQuestionMetrics();
                    created.setSessionQuestion(sessionQuestion);
                    return created;
                });
        metrics.setLastAttemptPassedTestCases(response.passedTestCases());
        metrics.setLastAttemptTotalTestCases(response.totalTestCases());
        metrics.setBestPassedTestCases(
                Math.max(metrics.getBestPassedTestCases(), response.passedTestCases()));
        if (response.status() == ExecutionStatus.ACCEPTED) {
            metrics.setAcceptedAttemptCount(metrics.getAcceptedAttemptCount() + 1);
        } else {
            metrics.setUnsuccessfulAttemptCount(metrics.getUnsuccessfulAttemptCount() + 1);
        }
        metricsRepository.save(metrics);
        return response;
    }

    private void executeScript(Connection connection, String script) throws SQLException {
        if (script == null || script.isBlank()) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            for (String sql : script.split(";")) {
                if (!sql.strip().isEmpty()) {
                    statement.execute(sql);
                }
            }
        }
    }

    private String resultSetToTabSeparated(ResultSet resultSet) throws SQLException {
        ResultSetMetaData metadata = resultSet.getMetaData();
        int columns = metadata.getColumnCount();
        List<String> lines = new ArrayList<>();
        while (resultSet.next()) {
            List<String> values = new ArrayList<>();
            for (int i = 1; i <= columns; i++) {
                values.add(resultSet.getString(i) == null
                        ? "NULL"
                        : resultSet.getString(i));
            }
            lines.add(String.join("\t", values));
        }
        return String.join("\n", lines);
    }

    private String normalize(String value) {
        return value == null
                ? ""
                : value.replace("\r\n", "\n").replace('\r', '\n').strip();
    }
}
