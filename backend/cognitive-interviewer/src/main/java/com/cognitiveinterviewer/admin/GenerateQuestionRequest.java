package com.cognitiveinterviewer.admin;

import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record GenerateQuestionRequest(
        @NotNull Category category,
        @NotNull Difficulty difficulty,
        @Min(1) @Max(300) Integer timeLimitMinutes
) {}
