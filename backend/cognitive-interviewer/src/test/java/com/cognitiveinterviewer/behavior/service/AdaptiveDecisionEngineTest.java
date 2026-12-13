package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdaptiveDecisionEngineTest {

    private AdaptiveDecisionEngine engine;

    private final LocalDateTime now =
            LocalDateTime.of(2026, 12, 9, 15, 0);

    @BeforeEach
    void setUp() {
        engine = new AdaptiveDecisionEngine();
    }

    @Test
    void testingShouldChangeToCoachingWhenScoreIs40OrAbove() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.TESTING,
                45,
                null,
                now
        );

        assertEquals(AdaptiveMode.COACHING, result);
    }

    @Test
    void testingShouldRemainTestingWhenScoreIsBelow40() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.TESTING,
                25,
                null,
                now
        );

        assertEquals(AdaptiveMode.TESTING, result);
    }

    @Test
    void coachingShouldChangeToRecoveryWhenScoreIs60OrAbove() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.COACHING,
                65,
                null,
                now
        );

        assertEquals(AdaptiveMode.RECOVERY, result);
    }

    @Test
    void coachingShouldChangeToReassessmentWhenScoreIs25OrBelow() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.COACHING,
                20,
                null,
                now
        );

        assertEquals(AdaptiveMode.REASSESSMENT, result);
    }

    @Test
    void recoveryShouldChangeToReassessmentWhenScoreIs35OrBelow() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.RECOVERY,
                30,
                null,
                now
        );

        assertEquals(AdaptiveMode.REASSESSMENT, result);
    }

    @Test
    void reassessmentShouldReturnToTestingWhenScoreIs20OrBelow() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.REASSESSMENT,
                15,
                null,
                now
        );

        assertEquals(AdaptiveMode.TESTING, result);
    }

    @Test
    void reassessmentShouldReturnToCoachingWhenScoreIs45OrAbove() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.REASSESSMENT,
                50,
                null,
                now
        );

        assertEquals(AdaptiveMode.COACHING, result);
    }

    @Test
    void shouldNotChangeModeDuringCooldown() {

        LocalDateTime lastTransition =
                now.minusSeconds(10);

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.TESTING,
                70,
                lastTransition,
                now
        );

        assertEquals(AdaptiveMode.TESTING, result);
    }

    @Test
    void shouldAllowTransitionAfterCooldown() {

        LocalDateTime lastTransition =
                now.minusSeconds(31);

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.TESTING,
                70,
                lastTransition,
                now
        );

        assertEquals(AdaptiveMode.COACHING, result);
    }

    @Test
    void completedModeShouldNeverChange() {

        AdaptiveMode result = engine.decideNextMode(
                AdaptiveMode.COMPLETED,
                80,
                null,
                now
        );

        assertEquals(AdaptiveMode.COMPLETED, result);
    }
}