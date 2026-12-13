
package com.cognitiveinterviewer.execution.service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.cognitiveinterviewer.execution.dto.CodeExecutionRequest;
import com.cognitiveinterviewer.execution.dto.CodeExecutionResponse;
import com.cognitiveinterviewer.execution.dto.ExecutionStatus;
import com.cognitiveinterviewer.execution.runner.JavaCompilerRunner;
import com.cognitiveinterviewer.execution.runner.JavaProgramRunner;
import com.cognitiveinterviewer.execution.runner.JavaTestCaseEvaluator;
import com.cognitiveinterviewer.execution.runner.JavaWorkspaceManager;
import com.cognitiveinterviewer.execution.entity.ExecutionAttempt;
import com.cognitiveinterviewer.execution.repository.ExecutionAttemptRepository;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.behavior.service.CandidateBaselineLearningService;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.question.entity.ExecutionType;
import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.repository.QuestionTestCaseRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@Service
public class JavaExecutionService {

    private final InterviewSessionRepository sessionRepository;
    private final QuestionTestCaseRepository testCaseRepository;
    private final JavaCompilerRunner compilerRunner;
    private final JavaTestCaseEvaluator testCaseEvaluator;
    private final JavaWorkspaceManager workspaceManager;
    private final ExecutionAttemptRepository attemptRepository;
    private final SessionQuestionMetricsRepository metricsRepository;
    private final SessionQuestionAdaptiveStateRepository stateRepository;
    private final CandidateBaselineLearningService baselineLearningService;
    private static final Logger log =
            LoggerFactory.getLogger(JavaExecutionService.class);

    public JavaExecutionService(
            InterviewSessionRepository sessionRepository,
            QuestionTestCaseRepository testCaseRepository,
            JavaCompilerRunner compilerRunner,
            JavaTestCaseEvaluator testCaseEvaluator,
            JavaWorkspaceManager workspaceManager,
            ExecutionAttemptRepository attemptRepository,
            SessionQuestionMetricsRepository metricsRepository,
            SessionQuestionAdaptiveStateRepository stateRepository,
            CandidateBaselineLearningService baselineLearningService
    ) {
        this.sessionRepository = sessionRepository;
        this.testCaseRepository = testCaseRepository;
        this.compilerRunner = compilerRunner;
        this.testCaseEvaluator = testCaseEvaluator;
        this.workspaceManager = workspaceManager;
        this.attemptRepository = attemptRepository;
        this.metricsRepository = metricsRepository;
        this.stateRepository = stateRepository;
        this.baselineLearningService = baselineLearningService;
    }

    public CodeExecutionResponse execute(
            Long sessionId,
            Long sessionQuestionId,
            String candidateEmail,
            CodeExecutionRequest request
    ) throws IOException, InterruptedException {

        // 1. Verify session ownership.
        InterviewSession session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, candidateEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview session not found"
                ));

        // 2. Only allow execution during an active interview.
        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview session is not in progress"
            );
        }
        if (session.getExpiresAt() != null
                && java.time.LocalDateTime.now().isAfter(session.getExpiresAt())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview time has expired"
            );
        }

        // 3. Verify the question belongs to this session.
        SessionQuestion sessionQuestion = session.getSessionQuestions()
                .stream()
                .filter(question ->
                        question.getId().equals(sessionQuestionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question not found in this interview session"
                ));

        Long questionId = sessionQuestion.getQuestion().getId();

        // 4. Load both public and hidden active test cases.
        List<QuestionTestCase> testCases = testCaseRepository
                .findByQuestion_IdAndActiveTrueOrderBySequenceOrderAsc(
                        questionId
                );

        if (testCases.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No active test cases are configured for this question"
            );
        }

        Path workspace = null;

        try {
            // 5. Create isolated temporary working directory.
            workspace = workspaceManager.createWorkspace();

            // 6. Compile candidate source code.
            var question = sessionQuestion.getQuestion();
            JavaCompilerRunner.CompilationResult compilation;
            if (question.getExecutionType() == ExecutionType.METHOD) {
                String harness;
                try {
                    harness = testCaseEvaluator.buildMethodHarness(question, testCases);
                } catch (IOException | IllegalArgumentException exception) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Method question metadata or structured test cases are invalid"
                    );
                }
                compilation = compilerRunner.compileMethod(
                        workspace,
                        request.sourceCode(),
                        question.getRequiredClassName(),
                        harness
                );
            } else {
                compilation = compilerRunner.compile(workspace, request.sourceCode());
            }

            if (compilation.timedOut()) {
                CodeExecutionResponse response = new CodeExecutionResponse(
                        ExecutionStatus.TIME_LIMIT_EXCEEDED,
                        0,
                        testCases.size(),
                        0,
                        compilation.output(),
                        List.of()
                );
                recordAttempt(sessionQuestion, response);
                updateExecutionMetrics(sessionQuestion, response);
                return response;
            }

            if (!compilation.successful()) {
                CodeExecutionResponse response = new CodeExecutionResponse(
                        ExecutionStatus.COMPILATION_ERROR,
                        0,
                        testCases.size(),
                        0,
                        compilation.output(),
                        List.of()
                );
                recordAttempt(sessionQuestion, response);
                updateExecutionMetrics(sessionQuestion, response);
                return response;
            }

            // 7. Execute all active test cases.
            var evaluation = question.getExecutionType() == ExecutionType.METHOD
                    ? testCaseEvaluator.evaluateMethod(workspace, testCases, question)
                    : testCaseEvaluator.evaluate(workspace, testCases);

            // 8. Determine overall execution status.
            ExecutionStatus status;

            if (evaluation.timedOut()) {
                status = ExecutionStatus.TIME_LIMIT_EXCEEDED;
            } else if (evaluation.runtimeError()
                    || evaluation.outputLimitExceeded()) {
                status = ExecutionStatus.RUNTIME_ERROR;
            } else if (evaluation.passedTestCases()
                    == evaluation.totalTestCases()) {
                status = ExecutionStatus.ACCEPTED;
            } else {
                status = ExecutionStatus.WRONG_ANSWER;
            }

            CodeExecutionResponse response = new CodeExecutionResponse(
                    status,
                    evaluation.passedTestCases(),
                    evaluation.totalTestCases(),
                    evaluation.executionTimeMs(),
                    null,
                    evaluation.testResults()
            );
            recordAttempt(sessionQuestion, response);
            updateExecutionMetrics(sessionQuestion, response);
            return response;

        } finally {
            if (workspace != null) {
                try {
                    workspaceManager.deleteWorkspace(workspace);
                } catch (IOException | RuntimeException exception) {
                    log.error(
                            "Failed to clean execution workspace: {}",
                            workspace,
                            exception
                    );
                }
            }
        }
    }

    private void recordAttempt(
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
    }

    private void updateExecutionMetrics(
            SessionQuestion sessionQuestion,
            CodeExecutionResponse response
    ) {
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
                Math.max(metrics.getBestPassedTestCases(), response.passedTestCases())
        );

        if (response.status() == ExecutionStatus.ACCEPTED) {
            metrics.setAcceptedAttemptCount(metrics.getAcceptedAttemptCount() + 1);
        } else if (response.status() != ExecutionStatus.COMPILATION_ERROR) {
            metrics.setUnsuccessfulAttemptCount(metrics.getUnsuccessfulAttemptCount() + 1);
        }

        metricsRepository.save(metrics);

        if (response.status() == ExecutionStatus.ACCEPTED) {
            SessionQuestionAdaptiveState state = stateRepository
                    .findBySessionQuestion_Id(sessionQuestion.getId())
                    .orElse(null);

            if (state != null
                    && !state.isBaselineLearned()
                    && (state.getCurrentMode() == AdaptiveMode.TESTING
                    || state.getCurrentMode() == AdaptiveMode.REASSESSMENT)) {
                baselineLearningService.learnFromSuccessfulAttempt(
                        sessionQuestion.getSession().getCandidate(),
                        sessionQuestion.getQuestion().getCategory(),
                        sessionQuestion.getQuestion().getDifficulty(),
                        metrics
                );
                state.setBaselineLearned(true);
                stateRepository.save(state);
            }
        }
    }
}
