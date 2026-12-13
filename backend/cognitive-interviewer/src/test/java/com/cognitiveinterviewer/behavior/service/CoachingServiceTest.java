package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.admin.OllamaQuestionGenerator;
import com.cognitiveinterviewer.behavior.dto.CoachingRequest;
import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import com.cognitiveinterviewer.execution.dto.ExecutionStatus;
import com.cognitiveinterviewer.execution.entity.ExecutionAttempt;
import com.cognitiveinterviewer.execution.repository.ExecutionAttemptRepository;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.Question;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CoachingServiceTest {

    private static final long SESSION_ID = 4L;
    private static final long SESSION_QUESTION_ID = 13L;
    private static final String CANDIDATE_EMAIL = "candidate@example.com";

    private InterviewSessionRepository sessionRepository;
    private SessionQuestionMetricsRepository metricsRepository;
    private SessionQuestionAdaptiveStateRepository stateRepository;
    private ExecutionAttemptRepository attemptRepository;
    private OllamaQuestionGenerator ollama;
    private CoachingService service;
    private SessionQuestionMetrics metrics;

    @BeforeEach
    void setUp() {
        sessionRepository = mock(InterviewSessionRepository.class);
        metricsRepository = mock(SessionQuestionMetricsRepository.class);
        stateRepository = mock(SessionQuestionAdaptiveStateRepository.class);
        attemptRepository = mock(ExecutionAttemptRepository.class);
        ollama = mock(OllamaQuestionGenerator.class);
        service = new CoachingService(
                sessionRepository,
                metricsRepository,
                stateRepository,
                attemptRepository,
                ollama
        );
        metrics = new SessionQuestionMetrics();
        when(metricsRepository.findBySessionQuestion_Id(SESSION_QUESTION_ID))
                .thenReturn(Optional.of(metrics));
        when(metricsRepository.save(any(SessionQuestionMetrics.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void generatesThreeProgressiveHintsFromQuestionCodeAndAttempts() {
        InterviewSession session = new InterviewSession();
        session.setStatus(SessionStatus.IN_PROGRESS);

        Question question = mock(Question.class);
        when(question.getTitle()).thenReturn("Longest Increasing Subsequence");
        when(question.getCategory()).thenReturn(Category.DSA);
        when(question.getDifficulty()).thenReturn(Difficulty.MEDIUM);
        when(question.getDescription()).thenReturn("Find the length of the longest strictly increasing subsequence.");
        when(question.getConstraints()).thenReturn("The input can contain up to 1000 integers.");
        when(question.getExamples()).thenReturn("Input: 2, 1, 3. Output: 2.");

        SessionQuestion sessionQuestion = mock(SessionQuestion.class);
        when(sessionQuestion.getId()).thenReturn(SESSION_QUESTION_ID);
        when(sessionQuestion.getQuestion()).thenReturn(question);
        session.getSessionQuestions().add(sessionQuestion);
        when(sessionRepository.findByIdAndCandidate_Email(SESSION_ID, CANDIDATE_EMAIL))
                .thenReturn(Optional.of(session));

        SessionQuestionAdaptiveState state = new SessionQuestionAdaptiveState();
        state.setCurrentMode(AdaptiveMode.COACHING);
        when(stateRepository.findBySessionQuestion_Id(SESSION_QUESTION_ID))
                .thenReturn(Optional.of(state));

        ExecutionAttempt attempt = new ExecutionAttempt();
        attempt.setStatus(ExecutionStatus.WRONG_ANSWER);
        attempt.setPassedTestCases(1);
        attempt.setTotalTestCases(3);
        attempt.setExecutionTimeMs(120);
        when(attemptRepository.findBySessionQuestion_IdOrderByAttemptedAtAsc(SESSION_QUESTION_ID))
                .thenReturn(List.of(attempt));
        when(ollama.generateText(anyString()))
                .thenReturn("Compare the current value with the sequence built so far.")
                .thenReturn("Consider maintaining the smallest tail value for each subsequence length.")
                .thenReturn("Update the tails array with a binary search for the first value not less than the current number.");

        CoachingRequest request = new CoachingRequest("int[] values = {2, 1, 3};");

        var first = service.getNextHint(SESSION_ID, SESSION_QUESTION_ID, CANDIDATE_EMAIL, request);
        var second = service.getNextHint(SESSION_ID, SESSION_QUESTION_ID, CANDIDATE_EMAIL, request);
        var third = service.getNextHint(SESSION_ID, SESSION_QUESTION_ID, CANDIDATE_EMAIL, request);

        assertEquals(1, first.hintLevel());
        assertEquals(2, second.hintLevel());
        assertEquals(3, third.hintLevel());
        assertEquals(3, metrics.getHintRequestCount());

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(ollama, times(3)).generateText(promptCaptor.capture());
        List<String> prompts = promptCaptor.getAllValues();
        assertTrue(prompts.get(0).contains("Longest Increasing Subsequence"));
        assertTrue(prompts.get(0).contains("up to 1000 integers"));
        assertTrue(prompts.get(0).contains("Input: 2, 1, 3"));
        assertTrue(prompts.get(0).contains("int[] values = {2, 1, 3};"));
        assertTrue(prompts.get(0).contains("Attempt: WRONG_ANSWER, 120 ms."));
        assertTrue(prompts.get(0).contains("one small conceptual observation"));
        assertTrue(prompts.get(1).contains("Suggest a relevant algorithm or data structure"));
        assertTrue(prompts.get(2).contains("one more concrete next step"));
        assertFalse(prompts.get(0).contains("hidden input values"));

        ResponseStatusException limitError = assertThrows(
                ResponseStatusException.class,
                () -> service.getNextHint(SESSION_ID, SESSION_QUESTION_ID, CANDIDATE_EMAIL, request)
        );
        assertEquals(HttpStatus.CONFLICT, limitError.getStatusCode());
        verify(ollama, times(3)).generateText(anyString());
    }
}
