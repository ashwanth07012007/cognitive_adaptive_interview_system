package com.cognitiveinterviewer.interview.dto;

import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;

import java.time.LocalDateTime;
import java.util.List;

public record InterviewSessionResponse(

        Long id,
        String status,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        String title,
        String description,
        int durationMinutes,
        boolean published,
        LocalDateTime availableAt,
        LocalDateTime scheduledEndAt,
        LocalDateTime expiresAt,
        String completionReason,
        String candidateName,
        List<SessionQuestionResponse> questions

) {

    public static InterviewSessionResponse from(
            InterviewSession session
    ) {

        List<SessionQuestionResponse> questions =
                session.getSessionQuestions()
                        .stream()
                        .map(SessionQuestionResponse::from)
                        .toList();

        return new InterviewSessionResponse(
                session.getId(),
                session.getStatus().name(),
                session.getCreatedAt(),
                session.getStartedAt(),
                session.getCompletedAt(),
                session.getTitle(),
                session.getDescription(),
                session.getDurationMinutes(),
                session.isPublished(),
                session.getAvailableAt(),
                session.getScheduledEndAt(),
                session.getExpiresAt(),
                session.getCompletionReason() == null ? null : session.getCompletionReason().name(),
                session.getCandidate().getFullName(),
                questions
        );
    }
}