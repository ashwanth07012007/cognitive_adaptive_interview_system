package com.cognitiveinterviewer.interview.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

public record CreateSessionRequest(

        @NotEmpty
        @Size(max = 10)
        List<@NotNull Long> questionIds,

        @NotEmpty
        List<@NotNull Long> candidateIds,

        @NotBlank
        @Size(max = 200)
        String title,

        @Size(max = 2000)
        String description,

        @NotNull
        @Min(5)
        @Max(300)
        Integer durationMinutes,

        LocalDateTime availableAt,

        LocalDateTime scheduledEndAt,

        Boolean publish

) {}