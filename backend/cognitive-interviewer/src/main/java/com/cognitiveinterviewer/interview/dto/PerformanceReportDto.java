package com.cognitiveinterviewer.interview.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PerformanceReportDto(
        Long sessionId,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        double overallBehaviorPercentage,
        double overallCodePercentage,
        double combinedPercentage,
        String summary,
        List<String> strengths,
        List<String> areasForImprovement,
        List<QuestionReportDto> questions,
        List<AdaptiveTransitionDto> adaptiveTransitions,
        int totalHints,
        int totalAttempts,
        int questionsCompleted,
        int questionsAccepted,
        int executionErrors,
        int timeouts,
        int coachingTransitions,
        long averageExecutionTimeMs,
        String scoringFormula
) {
    public record QuestionReportDto(
            int sequenceOrder,
            Long questionId,
            String title,
            String difficulty,
            double codePercentage,
            double behaviorPercentage,
            int bestPassedTestCases,
            int bestTotalTestCases,
            int attemptCount,
            long averageExecutionTimeMs,
            long longestPauseMs,
            int hintRequests,
            int unsuccessfulAttempts,
            int acceptedAttempts,
            String currentAdaptiveMode,
            List<AttemptDto> attempts
    ) {}

    public record AttemptDto(
            Long id,
            String status,
            int passedTestCases,
            int totalTestCases,
            long executionTimeMs,
            LocalDateTime attemptedAt
    ) {}

    public record AdaptiveTransitionDto(
            int sequenceOrder,
            String fromMode,
            String toMode,
            int struggleScore,
            LocalDateTime transitionedAt
    ) {}
}
