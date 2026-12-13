
package com.cognitiveinterviewer.behavior.dto;

public record CoachingResponse(
        Long sessionQuestionId,
        int hintLevel,
        String message,
        String currentMode
) {
}
