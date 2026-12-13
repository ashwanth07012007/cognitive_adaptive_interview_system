package com.cognitiveinterviewer.behavior.service;
import com.cognitiveinterviewer.behavior.entity.CandidateBehaviorBaseline;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import org.springframework.stereotype.Component;

@Component
public class BehaviorScoreCalculator {

    public BehaviorScore calculate(SessionQuestionMetrics metrics) {

        double pauseScore = calculatePauseScore(metrics);
        double deletionScore = calculateDeletionScore(metrics);
        double editingScore = calculateEditingScore(metrics);
        double hintScore = calculateHintScore(metrics);

        double totalScore =
                pauseScore + deletionScore + editingScore + hintScore;

        double progressScore = calculateProgressScore(metrics);

        return new BehaviorScore(
                round(pauseScore),
                round(deletionScore),
                round(editingScore),
                round(hintScore),
                round(totalScore),
                round(progressScore)
        );
    }

    public BehaviorScore calculate(
            SessionQuestionMetrics metrics,
            CandidateBehaviorBaseline baseline) {

        // Not enough personal data: use existing scoring.
        if (baseline == null || baseline.getSampleCount() < 3) {
            return calculate(metrics);
        }

        double activeMinutes = metrics.getActiveTimeMs() / 60000.0;

        double pauseScore = 0;
        double deletionScore = 0;
        double editingScore = 0;

        if (activeMinutes > 0) {

            // 1. Personalized pause score
            double currentPauseRate =
                    metrics.getPauseCount() / activeMinutes;

            double expectedPauseRate =
                    Math.max(baseline.getAveragePauseRate(), 0.5);

            double pauseDeviation =
                    (currentPauseRate / expectedPauseRate) - 1.0;

            pauseScore = Math.min(
                    Math.max(pauseDeviation, 0),
                    1.0
            ) * 25.0;

            // 2. Personalized correction score
            long totalEdits = metrics.getTotalEditCount();

            if (totalEdits > 0) {

                double currentCorrectionRatio =
                        (double) metrics.getBackspaceCount() / totalEdits;

                double expectedCorrectionRatio =
                        Math.max(baseline.getAverageCorrectionRatio(), 0.05);

                double correctionDeviation =
                        (currentCorrectionRatio / expectedCorrectionRatio) - 1.0;

                deletionScore = Math.min(
                        Math.max(correctionDeviation, 0),
                        1.0
                ) * 20.0;
            }

            // 3. Personalized editing speed score
            double currentEditsPerMinute =
                    metrics.getTotalEditCount() / activeMinutes;

            double expectedEditsPerMinute =
                    baseline.getAverageEditsPerMinute();

            if (expectedEditsPerMinute > 0) {

                double slowdown =
                        (expectedEditsPerMinute - currentEditsPerMinute)
                                / expectedEditsPerMinute;

                editingScore = Math.min(
                        Math.max(slowdown / 0.5, 0),
                        1.0
                ) * 15.0;
            }
        }

        // Hint score remains independent of the personal baseline.
        double hintScore = calculateHintScore(metrics);

        double totalScore =
                pauseScore + deletionScore + editingScore + hintScore;

        double progressScore = calculateProgressScore(metrics);

        return new BehaviorScore(
                round(pauseScore),
                round(deletionScore),
                round(editingScore),
                round(hintScore),
                round(totalScore),
                round(progressScore)
        );
    }

    // Historical struggle score: maximum 25
    private double calculatePauseScore(SessionQuestionMetrics metrics) {
        double countScore =
                Math.min(metrics.getPauseCount() / 5.0, 1.0) * 12.5;

        double durationScore =
                Math.min(metrics.getLongestPauseMs() / 60000.0, 1.0) * 12.5;

        return countScore + durationScore;
    }

    // Historical struggle score: maximum 20
    private double calculateDeletionScore(SessionQuestionMetrics metrics) {
        if (metrics.getTotalEditCount() == 0) {
            return 0;
        }

        double deletionRatio =
                (double) metrics.getBackspaceCount()
                        / metrics.getTotalEditCount();

        return Math.min(deletionRatio / 2.0, 1.0) * 20;
    }

    // Historical struggle score: maximum 15
    private double calculateEditingScore(SessionQuestionMetrics metrics) {
        if (metrics.getActiveTimeMs() <= 0) {
            return 0;
        }

        double activeMinutes = metrics.getActiveTimeMs() / 60000.0;
        double editsPerMinute =
                metrics.getTotalEditCount() / activeMinutes;

        return Math.min(editsPerMinute / 40.0, 1.0) * 15;
    }

    // Historical struggle score: maximum 20
    private double calculateHintScore(SessionQuestionMetrics metrics) {
        return Math.min(metrics.getHintRequestCount() / 2.0, 1.0) * 20;
    }

    // Recent progress score: maximum 40
    private double calculateProgressScore(SessionQuestionMetrics metrics) {

        double recentEdits = metrics.getRecentEditActivity();
        double recentBackspaces = metrics.getRecentBackspaceActivity();
        double recentActiveTime = metrics.getRecentActiveTimeMs();
        double recentPauses = metrics.getRecentPauseActivity();

        // Require meaningful recent activity before rewarding progress.
        if (recentEdits < 3 || recentActiveTime < 10000) {
            return 0;
        }

        // More recent edits provide stronger evidence of progress.
        double editFactor = Math.min(recentEdits / 12.0, 1.0);

        // Reward editing with fewer corrections.
        double backspaceRatio = Math.min(
                recentBackspaces / recentEdits,
                1.0
        );
        double editingQuality = 1.0 - backspaceRatio;

        // Require sustained activity rather than a brief burst.
        double activeTimeFactor = Math.min(
                recentActiveTime / 45000.0,
                1.0
        );

        // Frequent recent pauses reduce the progress reward.
        double pausePenalty = Math.min(recentPauses / 3.0, 1.0) * 0.25;
        double pauseFactor = 1.0 - pausePenalty;

        return 40.0
                * editFactor
                * editingQuality
                * activeTimeFactor
                * pauseFactor;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record BehaviorScore(
            double pauseScore,
            double deletionScore,
            double editingScore,
            double hintScore,
            double totalScore,
            double progressScore
    ) {}
}