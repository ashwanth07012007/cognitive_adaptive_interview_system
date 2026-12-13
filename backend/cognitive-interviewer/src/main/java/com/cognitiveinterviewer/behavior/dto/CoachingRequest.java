package com.cognitiveinterviewer.behavior.dto;

import jakarta.validation.constraints.Size;

public record CoachingRequest(
        @Size(max = 16000) String currentCode
) {
}
