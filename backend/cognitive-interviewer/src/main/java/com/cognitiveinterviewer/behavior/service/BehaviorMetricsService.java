
package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.behavior.dto.BehaviorMetricsRequest;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class BehaviorMetricsService {

    private final InterviewSessionRepository sessionRepository;
    private final SessionQuestionMetricsRepository metricsRepository;

    public BehaviorMetricsService(
            InterviewSessionRepository sessionRepository,
            SessionQuestionMetricsRepository metricsRepository) {

        this.sessionRepository = sessionRepository;
        this.metricsRepository = metricsRepository;
    }

    @Transactional
    public void updateMetrics(
            Long sessionId,
            Long sessionQuestionId,
            String candidateEmail,
            BehaviorMetricsRequest request) {

        // 1. Find the candidate's interview session.
        InterviewSession session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, candidateEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview session not found"
                ));

        // 2. Ensure the interview is active.
        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview session is not in progress"
            );
        }
        if (session.getExpiresAt() != null
                && LocalDateTime.now().isAfter(session.getExpiresAt())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview time has expired"
            );
        }

        // 3. Verify question ownership.
        SessionQuestion sessionQuestion = session.getSessionQuestions()
                .stream()
                .filter(item -> item.getId().equals(sessionQuestionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question does not belong to this interview session"
                ));

        // 4. Load existing metrics or create a new record.
        SessionQuestionMetrics metrics = metricsRepository
                .findBySessionQuestion_Id(sessionQuestionId)
                .orElseGet(() -> {
                    SessionQuestionMetrics newMetrics =
                            new SessionQuestionMetrics();

                    newMetrics.setSessionQuestion(sessionQuestion);
                    return newMetrics;
                });

        // 5. Calculate newly observed activity.
        long newEdits = Math.max(
                0,
                request.totalEditCount() - metrics.getTotalEditCount()
        );

        long newBackspaces = Math.max(
                0,
                request.backspaceCount() - metrics.getBackspaceCount()
        );

        long newPauses = Math.max(
                0,
                request.pauseCount() - metrics.getPauseCount()
        );

        long newActiveTime = Math.max(
                0,
                request.activeTimeMs() - metrics.getActiveTimeMs()
        );

        // 6. Apply exponential decay to previous activity.
        LocalDateTime now = LocalDateTime.now();

        double decay = 1.0;

        if (metrics.getLastActivitySnapshotAt() != null) {

            long elapsedSeconds = Math.max(
                    0,
                    Duration.between(
                            metrics.getLastActivitySnapshotAt(),
                            now
                    ).getSeconds()
            );

            decay = Math.exp(-elapsedSeconds / 60.0);
        }

        // 7. Update recent activity independently.
        metrics.setRecentEditActivity(
                metrics.getRecentEditActivity() * decay + newEdits
        );

        metrics.setRecentBackspaceActivity(
                metrics.getRecentBackspaceActivity() * decay + newBackspaces
        );

        metrics.setRecentPauseActivity(
                metrics.getRecentPauseActivity() * decay + newPauses
        );

        metrics.setRecentActiveTimeMs(
                metrics.getRecentActiveTimeMs() * decay + newActiveTime
        );

        metrics.setLastActivitySnapshotAt(now);

        // 8. Preserve cumulative metrics.
        metrics.setActiveTimeMs(
                Math.max(metrics.getActiveTimeMs(), request.activeTimeMs())
        );

        metrics.setTotalEditCount(
                Math.max(metrics.getTotalEditCount(), request.totalEditCount())
        );

        metrics.setBackspaceCount(
                Math.max(metrics.getBackspaceCount(), request.backspaceCount())
        );

        metrics.setPauseCount(
                Math.max(metrics.getPauseCount(), request.pauseCount())
        );

        metrics.setLongestPauseMs(
                Math.max(metrics.getLongestPauseMs(), request.longestPauseMs())
        );

        metrics.setHintRequestCount(
                Math.max(metrics.getHintRequestCount(), request.hintRequestCount())
        );
        metrics.setInactivityMs(
                request.inactivityMs() == null ? 0 : request.inactivityMs()
        );

        // 9. Persist cumulative and recent activity.
        metricsRepository.save(metrics);
    }
}
