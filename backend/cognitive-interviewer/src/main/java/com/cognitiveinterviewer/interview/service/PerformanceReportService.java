package com.cognitiveinterviewer.interview.service;

import com.cognitiveinterviewer.behavior.entity.AdaptiveTransition;
import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.repository.AdaptiveTransitionRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import com.cognitiveinterviewer.behavior.service.BehaviorScoreCalculator;
import com.cognitiveinterviewer.execution.entity.ExecutionAttempt;
import com.cognitiveinterviewer.execution.dto.ExecutionStatus;
import com.cognitiveinterviewer.execution.repository.ExecutionAttemptRepository;
import com.cognitiveinterviewer.interview.dto.PerformanceReportDto;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class PerformanceReportService {

    private final InterviewSessionRepository sessionRepository;
    private final ExecutionAttemptRepository attemptRepository;
    private final SessionQuestionMetricsRepository metricsRepository;
    private final SessionQuestionAdaptiveStateRepository stateRepository;
    private final AdaptiveTransitionRepository transitionRepository;
    private final BehaviorScoreCalculator behaviorScoreCalculator;

    public PerformanceReportService(
            InterviewSessionRepository sessionRepository,
            ExecutionAttemptRepository attemptRepository,
            SessionQuestionMetricsRepository metricsRepository,
            SessionQuestionAdaptiveStateRepository stateRepository,
            AdaptiveTransitionRepository transitionRepository,
            BehaviorScoreCalculator behaviorScoreCalculator
    ) {
        this.sessionRepository = sessionRepository;
        this.metricsRepository = metricsRepository;
        this.stateRepository = stateRepository;
        this.transitionRepository = transitionRepository;
        this.attemptRepository = attemptRepository;
        this.behaviorScoreCalculator = behaviorScoreCalculator;
    }

    public PerformanceReportDto generate(Long sessionId, String candidateEmail) {
        InterviewSession session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, candidateEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Interview session not found"));
        return generateForSession(session);
    }

    public PerformanceReportDto generateForAdmin(Long sessionId) {
        InterviewSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Interview session not found"));
        return generateForSession(session);
    }

    private PerformanceReportDto generateForSession(InterviewSession session) {
        Long sessionId = session.getId();
        if (session.getStatus() != SessionStatus.COMPLETED
                && session.getStatus() != SessionStatus.TIMED_OUT) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Performance report is available after completion");
        }

        List<PerformanceReportDto.QuestionReportDto> questionReports = new ArrayList<>();
        double codeTotal = 0;
        double behaviorTotal = 0;
        int totalHints = 0;
        int totalAttempts = 0;
        int questionsCompleted = 0;
        int questionsAccepted = 0;
        int executionErrors = 0;
        int timeouts = 0;
        long executionTimeTotal = 0;
        int executedAttemptCount = 0;

        for (SessionQuestion sq : session.getSessionQuestions()) {
            SessionQuestionMetrics metrics = metricsRepository
                    .findBySessionQuestion_Id(sq.getId()).orElse(null);
            SessionQuestionAdaptiveState state = stateRepository
                    .findBySessionQuestion_Id(sq.getId()).orElse(null);
            List<ExecutionAttempt> attempts = attemptRepository
                    .findBySessionQuestion_IdOrderByAttemptedAtAsc(sq.getId());

            int hintCount = metrics == null ? 0 : (int) metrics.getHintRequestCount();
            int unsuccessful = metrics == null ? 0 : metrics.getUnsuccessfulAttemptCount();
            int accepted = (int) attempts.stream()
                    .filter(attempt -> attempt.getStatus() == ExecutionStatus.ACCEPTED)
                    .count();
            int attemptsBestPassed = attempts.stream()
                    .mapToInt(ExecutionAttempt::getPassedTestCases)
                    .max()
                    .orElse(0);
            int bestPassed = metrics == null
                    ? attemptsBestPassed
                    : Math.max(metrics.getBestPassedTestCases(), attemptsBestPassed);
            int bestTotal = attempts.stream()
                    .map(ExecutionAttempt::getTotalTestCases)
                    .filter(total -> total > 0)
                    .max(Integer::compareTo)
                    .orElse(0);

            double codePercentage = bestTotal == 0
                    ? 0
                    : Math.round((bestPassed * 10000.0) / bestTotal) / 100.0;

            boolean hasBehaviorEvidence = metrics != null
                    && (metrics.getActiveTimeMs() > 0
                    || metrics.getPauseCount() > 0
                    || metrics.getTotalEditCount() > 0
                    || metrics.getHintRequestCount() > 0
                    || metrics.getLongestPauseMs() > 0);
            double behaviorPercentage = 0;
            if (hasBehaviorEvidence) {
                var score = behaviorScoreCalculator.calculate(metrics);
                behaviorPercentage = Math.max(0,
                        Math.round((100 - score.totalScore()) * 100.0) / 100.0);
            }
            if (!attempts.isEmpty()) {
                questionsCompleted++;
            }
            if (attempts.stream().anyMatch(attempt ->
                    attempt.getStatus() == ExecutionStatus.ACCEPTED)) {
                questionsAccepted++;
            }

            long averageTime = attempts.isEmpty() ? 0
                    : Math.round(attempts.stream()
                    .mapToLong(ExecutionAttempt::getExecutionTimeMs).average().orElse(0));

            for (ExecutionAttempt attempt : attempts) {
                executionTimeTotal += attempt.getExecutionTimeMs();
                executedAttemptCount++;
                if (attempt.getStatus() == ExecutionStatus.COMPILATION_ERROR
                        || attempt.getStatus() == ExecutionStatus.RUNTIME_ERROR
                        || attempt.getStatus() == ExecutionStatus.INTERNAL_ERROR) {
                    executionErrors++;
                } else if (attempt.getStatus() == ExecutionStatus.TIME_LIMIT_EXCEEDED) {
                    timeouts++;
                }
            }

            totalHints += hintCount;
            totalAttempts += attempts.size();
            codeTotal += codePercentage;
            behaviorTotal += behaviorPercentage;

            List<PerformanceReportDto.AttemptDto> attemptDtos = attempts.stream()
                    .map(attempt -> new PerformanceReportDto.AttemptDto(
                            attempt.getId(),
                            attempt.getStatus().name(),
                            attempt.getPassedTestCases(),
                            attempt.getTotalTestCases(),
                            attempt.getExecutionTimeMs(),
                            attempt.getAttemptedAt()))
                    .toList();

            questionReports.add(new PerformanceReportDto.QuestionReportDto(
                    sq.getSequenceOrder(),
                    sq.getQuestion().getId(),
                    sq.getQuestion().getTitle(),
                    sq.getQuestion().getDifficulty().name(),
                    codePercentage,
                    behaviorPercentage,
                    bestPassed,
                    bestTotal,
                    attempts.size(),
                    averageTime,
                    metrics == null ? 0 : metrics.getLongestPauseMs(),
                    hintCount,
                    unsuccessful,
                    accepted,
                    state == null ? "TESTING" : state.getCurrentMode().name(),
                    attemptDtos));
        }

        int questionCount = session.getSessionQuestions().size();
        double overallCode = questionCount == 0 ? 0 : round(codeTotal / questionCount);
        double overallBehavior = questionCount == 0 ? 0 : round(behaviorTotal / questionCount);
        double combined = round(overallBehavior * 0.5 + overallCode * 0.5);

        List<PerformanceReportDto.AdaptiveTransitionDto> transitionDtos = new ArrayList<>();
        int coachingTransitions = 0;
        for (AdaptiveTransition transition : transitionRepository
                .findBySessionQuestion_Session_IdOrderByTransitionedAtAsc(sessionId)) {
            if (transition.getToMode() == AdaptiveMode.COACHING
                    || transition.getToMode() == AdaptiveMode.RECOVERY) {
                coachingTransitions++;
            }
            transitionDtos.add(new PerformanceReportDto.AdaptiveTransitionDto(
                    transition.getSessionQuestion().getSequenceOrder(),
                    transition.getFromMode().name(),
                    transition.getToMode().name(),
                    transition.getStruggleScore(),
                    transition.getTransitionedAt()));
        }

        List<String> strengths = new ArrayList<>();
        List<String> improvements = new ArrayList<>();
        if (overallCode >= 80) strengths.add("Strong test-case pass performance");
        if (overallBehavior >= 80) strengths.add("Controlled and independent problem-solving behavior");
        if (questionsCompleted > 0 && totalHints == 0) {
            strengths.add("Attempted coding questions with little or no assistance");
        }
        if (overallCode < 80) improvements.add("Improve correctness and test-case coverage");
        if (overallBehavior < 70) improvements.add("Reduce excessive pauses, deletions, and hesitation");
        if (totalHints > 0) improvements.add("Practice applying hints independently");
        if (strengths.isEmpty()) strengths.add("Interview activity was recorded for review");
        if (improvements.isEmpty()) improvements.add("Continue practicing timed coding challenges");

        String summary = combined >= 85
                ? "Excellent overall performance with strong coding and behavioral control."
                : combined >= 70
                ? "Good overall performance with clear areas for continued improvement."
                : "The interview shows significant room to improve correctness and problem-solving consistency.";

        long averageExecution = executedAttemptCount == 0 ? 0
                : Math.round((double) executionTimeTotal / executedAttemptCount);

        return new PerformanceReportDto(
                sessionId,
                session.getStartedAt(),
                session.getCompletedAt(),
                overallBehavior,
                overallCode,
                combined,
                summary,
                strengths,
                improvements,
                questionReports,
                transitionDtos,
                totalHints,
                totalAttempts,
                questionsCompleted,
                questionsAccepted,
                executionErrors,
                timeouts,
                coachingTransitions,
                averageExecution,
                "Behavior = 100 - recorded behavioral struggle (0 when behavioral data is missing); Code = best passed test cases / total test cases per question, averaged with unanswered questions scored 0; Combined = 50% behavior + 50% code.");
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

}
