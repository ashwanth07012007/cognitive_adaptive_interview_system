
package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.behavior.entity.CandidateBehaviorBaseline;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.repository.CandidateBehaviorBaselineRepository;
import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.user.entity.User;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CandidateBaselineLearningService {

    private final CandidateBehaviorBaselineRepository baselineRepository;

    public CandidateBaselineLearningService(
            CandidateBehaviorBaselineRepository baselineRepository) {
        this.baselineRepository = baselineRepository;
    }

    @Transactional
    public void learnFromSuccessfulAttempt(
            User candidate,
            Category category,
            Difficulty difficulty,
            SessionQuestionMetrics metrics) {

        // Reject invalid samples.
        if (candidate == null || candidate.getId() == null ||
                category == null || difficulty == null || metrics == null) {
            throw new IllegalArgumentException("Baseline learning data cannot be null");
        }

        long activeTimeMs = metrics.getActiveTimeMs();
        long totalEdits = metrics.getTotalEditCount();

        // Avoid learning from attempts without meaningful activity.
        if (activeTimeMs <= 0 || totalEdits <= 0) {
            return;
        }

        double activeMinutes = activeTimeMs / 60000.0;

        // Calculate this attempt's behavioral measurements.
        double pauseRate = metrics.getPauseCount() / activeMinutes;

        double correctionRatio =
                (double) metrics.getBackspaceCount() / totalEdits;

        double editsPerMinute = totalEdits / activeMinutes;

        CandidateBehaviorBaseline baseline =
                baselineRepository
                        .findByCandidate_IdAndCategoryAndDifficulty(
                                candidate.getId(),
                                category,
                                difficulty
                        )
                        .orElseGet(() -> {
                            CandidateBehaviorBaseline newBaseline =
                                    new CandidateBehaviorBaseline();

                            newBaseline.setCandidate(candidate);
                            newBaseline.setCategory(category);
                            newBaseline.setDifficulty(difficulty);

                            return newBaseline;
                        });

        int newSampleCount = baseline.getSampleCount() + 1;

        // Update running averages.
        baseline.setAveragePauseRate(
                calculateRunningAverage(
                        baseline.getAveragePauseRate(),
                        pauseRate,
                        newSampleCount
                )
        );

        baseline.setAverageCorrectionRatio(
                calculateRunningAverage(
                        baseline.getAverageCorrectionRatio(),
                        correctionRatio,
                        newSampleCount
                )
        );

        baseline.setAverageEditsPerMinute(
                calculateRunningAverage(
                        baseline.getAverageEditsPerMinute(),
                        editsPerMinute,
                        newSampleCount
                )
        );

        baseline.setSampleCount(newSampleCount);

        baselineRepository.save(baseline);
    }

    private double calculateRunningAverage(
            double oldAverage,
            double newSample,
            int newSampleCount) {

        return oldAverage +
                (newSample - oldAverage) / newSampleCount;
    }
}
