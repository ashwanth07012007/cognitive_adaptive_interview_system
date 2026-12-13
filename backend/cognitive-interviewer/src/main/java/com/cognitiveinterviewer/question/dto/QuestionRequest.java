package com.cognitiveinterviewer.question.dto;

import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.ExecutionType;
import jakarta.validation.constraints.*;

public record QuestionRequest(

        @NotBlank
        @Size(max = 200)
        String title,

        @NotBlank
        String description,

        @NotNull
        Category category,

        @NotNull
        Difficulty difficulty,

        @Size(max = 30)
        String expectedLanguage,

        String constraints,

        String examples,

        @NotNull
        @Min(1)
        @Max(300)
        Integer timeLimitMinutes,

        String starterCode,

        String sqlMetadata,

        ExecutionType executionType,

        String requiredClassName,

        String methodName,

        String parameterTypesJson,

        String returnType

) {}