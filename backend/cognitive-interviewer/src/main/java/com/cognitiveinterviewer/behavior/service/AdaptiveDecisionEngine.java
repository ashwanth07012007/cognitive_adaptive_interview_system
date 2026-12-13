package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

@Component
public class AdaptiveDecisionEngine {

    private static final int TESTING_TO_COACHING = 40;
    private static final int COACHING_TO_RECOVERY = 60;
    private static final int COACHING_TO_REASSESSMENT = 25;
    private static final int RECOVERY_TO_REASSESSMENT = 35;
    private static final int REASSESSMENT_TO_TESTING = 20;
    private static final int REASSESSMENT_TO_COACHING = 45;

    private static final long COOLDOWN_SECONDS = 30;

    public AdaptiveMode decideNextMode(
            AdaptiveMode currentMode,
            int struggleScore,
            LocalDateTime lastTransitionAt,
            LocalDateTime now
    ) {

        // Prevent rapid mode switching.
        if (lastTransitionAt != null) {
            long secondsSinceTransition =
                    Duration.between(lastTransitionAt, now).getSeconds();

            if (secondsSinceTransition < COOLDOWN_SECONDS) {
                return currentMode;
            }
        }

        return switch (currentMode) {

            case TESTING ->
                    struggleScore >= TESTING_TO_COACHING
                            ? AdaptiveMode.COACHING
                            : AdaptiveMode.TESTING;

            case COACHING -> {
                if (struggleScore >= COACHING_TO_RECOVERY) {
                    yield AdaptiveMode.RECOVERY;
                }

                if (struggleScore <= COACHING_TO_REASSESSMENT) {
                    yield AdaptiveMode.REASSESSMENT;
                }

                yield AdaptiveMode.COACHING;
            }

            case RECOVERY ->
                    struggleScore <= RECOVERY_TO_REASSESSMENT
                            ? AdaptiveMode.REASSESSMENT
                            : AdaptiveMode.RECOVERY;

            case REASSESSMENT -> {
                if (struggleScore <= REASSESSMENT_TO_TESTING) {
                    yield AdaptiveMode.TESTING;
                }

                if (struggleScore >= REASSESSMENT_TO_COACHING) {
                    yield AdaptiveMode.COACHING;
                }

                yield AdaptiveMode.REASSESSMENT;
            }

            case COMPLETED -> AdaptiveMode.COMPLETED;
        };
    }
}