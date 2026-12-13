package com.cognitiveinterviewer.admin;

import com.cognitiveinterviewer.interview.dto.PerformanceReportDto;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.interview.service.PerformanceReportService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AdminAnalyticsService {

    private final InterviewSessionRepository sessionRepository;
    private final PerformanceReportService reportService;

    public AdminAnalyticsService(
            InterviewSessionRepository sessionRepository,
            PerformanceReportService reportService
    ) {
        this.sessionRepository = sessionRepository;
        this.reportService = reportService;
    }

    public AdminAnalyticsDto getAnalytics() {
        List<InterviewSession> sessions =
                sessionRepository.findAllByOrderByCreatedAtDesc()
                        .stream()
                        .filter(InterviewSession::isPublished)
                        .toList();

        int attended = 0;
        int completed = 0;
        int inProgress = 0;
        int timedOut = 0;
        int neverAttended = 0;
        int scheduled = 0;
        double behaviorTotal = 0;
        double codeTotal = 0;
        double combinedTotal = 0;
        int reportCount = 0;
        List<AdminAnalyticsDto.AttendanceRowDto> rows = new ArrayList<>();

        for (InterviewSession session : sessions) {
            if (session.getStartedAt() != null) {
                attended++;
            } else if (session.getStatus() == SessionStatus.CREATED
                    || session.getStatus() == SessionStatus.SCHEDULED) {
                neverAttended++;
                scheduled++;
            }

            if (session.getStatus() == SessionStatus.COMPLETED) {
                completed++;
            } else if (session.getStatus() == SessionStatus.IN_PROGRESS) {
                inProgress++;
            } else if (session.getStatus() == SessionStatus.TIMED_OUT) {
                timedOut++;
            }

            Double behavior = null;
            Double code = null;
            Double combined = null;
            if (session.getStatus() == SessionStatus.COMPLETED
                    || session.getStatus() == SessionStatus.TIMED_OUT) {
                try {
                    PerformanceReportDto report =
                            reportService.generateForAdmin(session.getId());
                    behavior = report.overallBehaviorPercentage();
                    code = report.overallCodePercentage();
                    combined = report.combinedPercentage();
                    behaviorTotal += behavior;
                    codeTotal += code;
                    combinedTotal += combined;
                    reportCount++;
                } catch (RuntimeException ignored) {
                }
            }

            String attendanceStatus =
                    session.getStartedAt() == null
                            ? (session.getStatus() == SessionStatus.CANCELLED
                            ? "Cancelled"
                            : "Never attended")
                            : "Attended";

            rows.add(new AdminAnalyticsDto.AttendanceRowDto(
                    session.getId(),
                    session.getCandidate().getFullName(),
                    session.getCandidate().getEmail(),
                    session.getTitle() == null || session.getTitle().isBlank()
                            ? "Interview"
                            : session.getTitle(),
                    attendanceStatus,
                    session.getStatus().name(),
                    behavior,
                    code,
                    combined,
                    session.getCompletedAt()
            ));
        }

        return new AdminAnalyticsDto(
                sessions.size(),
                attended,
                completed,
                inProgress,
                timedOut,
                neverAttended,
                scheduled,
                reportCount == 0 ? 0 : round(behaviorTotal / reportCount),
                reportCount == 0 ? 0 : round(codeTotal / reportCount),
                reportCount == 0 ? 0 : round(combinedTotal / reportCount),
                rows
        );
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
