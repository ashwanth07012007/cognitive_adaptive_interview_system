package com.cognitiveinterviewer.interview.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record UpdateSessionRequest(
        @NotBlank @Size(max = 200) String title,
        @Min(5) @Max(300) int durationMinutes,
        LocalDateTime availableAt,
        LocalDateTime scheduledEndAt,
        List<Long> questionIds,
        @Size(max = 2000) String description,
        Boolean publish
) {}
