package com.cognitiveinterviewer.interview.dto;

import com.cognitiveinterviewer.interview.entity.SessionQuestion;

public record SessionQuestionResponse(
        Long sessionQuestionId,
        Long questionId,
        String title,
        String description,
        String category,
        String difficulty,
        Integer sequenceOrder,
        String constraints,
        String examples,
        String starterCode,
        String sqlMetadata
) {

    public static SessionQuestionResponse from(
            SessionQuestion sessionQuestion
    ) {

        var question = sessionQuestion.getQuestion();

        return new SessionQuestionResponse(
                sessionQuestion.getId(),
                question.getId(),
                question.getTitle(),
                question.getDescription(),
                question.getCategory().name(),
                question.getDifficulty().name(),
                sessionQuestion.getSequenceOrder(),
                question.getConstraints(),
                question.getExamples(),
                question.getStarterCode(),
                question.getSqlMetadata()
        );
    }
}