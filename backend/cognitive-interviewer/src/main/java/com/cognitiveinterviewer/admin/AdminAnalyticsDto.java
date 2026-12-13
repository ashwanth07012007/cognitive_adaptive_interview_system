package com.cognitiveinterviewer.admin;

import java.time.LocalDateTime;
import java.util.List;

public record AdminAnalyticsDto(
        int totalAssignedCandidates,
        int attendedCandidates,
        int completedCandidates,
        int inProgressCandidates,
        int timedOutCandidates,
        int neverAttendedCandidates,
        int scheduledCandidates,
        double averageBehaviorScore,
        double averageCodeScore,
        double averageCombinedScore,
        List<AttendanceRowDto> attendance
) {
    public record AttendanceRowDto(
            Long sessionId,
            String candidateName,
            String candidateEmail,
            String interviewTitle,
            String attendanceStatus,
            String interviewStatus,
            Double behavioralScore,
            Double codeScore,
            Double combinedScore,
            LocalDateTime completionDate
    ) {}
}
