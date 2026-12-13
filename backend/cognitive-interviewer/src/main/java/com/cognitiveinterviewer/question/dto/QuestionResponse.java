package com.cognitiveinterviewer.question.dto;

import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.ExecutionType;
import com.cognitiveinterviewer.question.entity.Question;

import java.time.LocalDateTime;

public record QuestionResponse(
        Long id,
        String title,
        String description,
        Category category,
        Difficulty difficulty,
        String expectedLanguage,
        String constraints,
        String examples,
        Integer timeLimitMinutes,
        String starterCode,
        String sqlMetadata,
        ExecutionType executionType,
        String requiredClassName,
        String methodName,
        String parameterTypesJson,
        String returnType,
        LocalDateTime createdAt
) {

    public static QuestionResponse from(Question question) {
        return new QuestionResponse(
                question.getId(),
                question.getTitle(),
                question.getDescription(),
                question.getCategory(),
                question.getDifficulty(),
                question.getExpectedLanguage(),
                question.getConstraints(),
                question.getExamples(),
                question.getTimeLimitMinutes(),
                question.getStarterCode(),
                question.getSqlMetadata(),
                question.getExecutionType(),
                question.getRequiredClassName(),
                question.getMethodName(),
                question.getParameterTypesJson(),
                question.getReturnType(),
                question.getCreatedAt()
        );
    }
}