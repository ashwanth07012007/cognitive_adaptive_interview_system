package com.cognitiveinterviewer.behavior.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record BehaviorMetricsRequest(

        @NotNull
        @PositiveOrZero
        @Max(86400000)
        Long activeTimeMs,

        @NotNull
        @PositiveOrZero
        @Max(1000000)
        Long totalEditCount,

        @NotNull
        @PositiveOrZero
        @Max(1000000)
        Long backspaceCount,

        @NotNull
        @PositiveOrZero
        @Max(100000)
        Long pauseCount,

        @NotNull
        @PositiveOrZero
        @Max(86400000)
        Long longestPauseMs,

        @NotNull
        @PositiveOrZero
        @Max(100000)
        Long hintRequestCount,

        @PositiveOrZero
        @Max(86400000)
        Long inactivityMs

) {}