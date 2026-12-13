
package com.cognitiveinterviewer.behavior.dto;

import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;

import java.time.LocalDateTime;

public record AdaptiveStateResponse(

        Long id,
        Long sessionQuestionId,
        String currentMode,
        int struggleScore,
        int coachingTransitionCount,
        LocalDateTime lastTransitionAt,
        LocalDateTime updatedAt

) {

    public static AdaptiveStateResponse from(
            SessionQuestionAdaptiveState state
    ) {

        return new AdaptiveStateResponse(
                state.getId(),
                state.getSessionQuestion().getId(),
                state.getCurrentMode().name(),
                state.getStruggleScore(),
                state.getCoachingTransitionCount(),
                state.getLastTransitionAt(),
                state.getUpdatedAt()
        );
    }
}
