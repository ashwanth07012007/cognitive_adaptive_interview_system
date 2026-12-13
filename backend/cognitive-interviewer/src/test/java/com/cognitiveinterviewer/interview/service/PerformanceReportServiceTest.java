package com.cognitiveinterviewer.interview.service;

import com.cognitiveinterviewer.behavior.repository.AdaptiveTransitionRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import com.cognitiveinterviewer.behavior.service.BehaviorScoreCalculator;
import com.cognitiveinterviewer.execution.dto.ExecutionStatus;
import com.cognitiveinterviewer.execution.entity.ExecutionAttempt;
import com.cognitiveinterviewer.execution.repository.ExecutionAttemptRepository;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.Question;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class PerformanceReportServiceTest {

    @Test
    void shouldCalculateScoresAndOutcomeCountsFromPersistedAttempts() {
        InterviewSessionRepository sessions = mock(InterviewSessionRepository.class);
        ExecutionAttemptRepository attempts = mock(ExecutionAttemptRepository.class);
        SessionQuestionMetricsRepository metrics = mock(SessionQuestionMetricsRepository.class);
        SessionQuestionAdaptiveStateRepository states =
                mock(SessionQuestionAdaptiveStateRepository.class);
        AdaptiveTransitionRepository transitions = mock(AdaptiveTransitionRepository.class);
        PerformanceReportService service = new PerformanceReportService(
                sessions,
                attempts,
                metrics,
                states,
                transitions,
                new BehaviorScoreCalculator()
        );

        InterviewSession session = mock(InterviewSession.class);
        when(session.getId()).thenReturn(22L);
        when(session.getStatus()).thenReturn(SessionStatus.COMPLETED);
        SessionQuestion attemptedQuestion =
                sessionQuestion(31L, 1, "Attempted question");
        SessionQuestion unansweredQuestion =
                sessionQuestion(32L, 2, "Unanswered question");
        when(session.getSessionQuestions()).thenReturn(List.of(
                attemptedQuestion,
                unansweredQuestion
        ));
        when(sessions.findByIdAndCandidate_Email(22L, "candidate@example.test"))
                .thenReturn(Optional.of(session));
        when(metrics.findBySessionQuestion_Id(31L)).thenReturn(Optional.empty());
        when(metrics.findBySessionQuestion_Id(32L)).thenReturn(Optional.empty());
        when(states.findBySessionQuestion_Id(31L)).thenReturn(Optional.empty());
        when(states.findBySessionQuestion_Id(32L)).thenReturn(Optional.empty());
        List<ExecutionAttempt> recordedAttempts = List.of(
                attempt(ExecutionStatus.ACCEPTED, 3, 4, 20),
                attempt(ExecutionStatus.COMPILATION_ERROR, 0, 4, 5),
                attempt(ExecutionStatus.TIME_LIMIT_EXCEEDED, 0, 4, 3000)
        );
        when(attempts.findBySessionQuestion_IdOrderByAttemptedAtAsc(31L))
                .thenReturn(recordedAttempts);
        when(attempts.findBySessionQuestion_IdOrderByAttemptedAtAsc(32L))
                .thenReturn(List.of());
        when(transitions.findBySessionQuestion_Session_IdOrderByTransitionedAtAsc(22L))
                .thenReturn(List.of());

        var report = service.generate(22L, "candidate@example.test");

        assertEquals(0, report.overallBehaviorPercentage());
        assertEquals(37.5, report.overallCodePercentage());
        assertEquals(18.75, report.combinedPercentage());
        assertEquals(1, report.questionsCompleted());
        assertEquals(1, report.questionsAccepted());
        assertEquals(1, report.executionErrors());
        assertEquals(1, report.timeouts());
        assertEquals(3, report.totalAttempts());
        assertEquals(75, report.questions().get(0).codePercentage());
        assertEquals(0, report.questions().get(1).codePercentage());
    }

    private SessionQuestion sessionQuestion(Long id, int order, String title) {
        SessionQuestion sessionQuestion = mock(SessionQuestion.class);
        Question question = mock(Question.class);
        when(sessionQuestion.getId()).thenReturn(id);
        when(sessionQuestion.getSequenceOrder()).thenReturn(order);
        when(sessionQuestion.getQuestion()).thenReturn(question);
        when(question.getId()).thenReturn(id + 100);
        when(question.getTitle()).thenReturn(title);
        when(question.getDifficulty()).thenReturn(Difficulty.EASY);
        return sessionQuestion;
    }

    private ExecutionAttempt attempt(
            ExecutionStatus status,
            int passed,
            int total,
            long executionTime
    ) {
        ExecutionAttempt attempt = mock(ExecutionAttempt.class);
        when(attempt.getStatus()).thenReturn(status);
        when(attempt.getPassedTestCases()).thenReturn(passed);
        when(attempt.getTotalTestCases()).thenReturn(total);
        when(attempt.getExecutionTimeMs()).thenReturn(executionTime);
        return attempt;
    }
}
