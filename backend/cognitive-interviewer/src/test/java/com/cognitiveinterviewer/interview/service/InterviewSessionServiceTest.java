package com.cognitiveinterviewer.interview.service;

import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.question.repository.QuestionRepository;
import com.cognitiveinterviewer.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class InterviewSessionServiceTest {

    private InterviewSessionRepository sessionRepository;
    private InterviewSessionService service;

    @BeforeEach
    void setUp() {
        sessionRepository = mock(InterviewSessionRepository.class);
        service = new InterviewSessionService(
                sessionRepository,
                mock(QuestionRepository.class),
                mock(UserRepository.class),
                mock(SessionQuestionAdaptiveStateRepository.class)
        );
    }

    @Test
    void startsAnAvailableScheduledSessionAndSetsItsExpiry() {
        InterviewSession session = new InterviewSession();
        session.setStatus(SessionStatus.SCHEDULED);
        session.setDurationMinutes(45);
        session.setAvailableAt(LocalDateTime.now().minusMinutes(1));
        session.setScheduledEndAt(LocalDateTime.now().plusMinutes(10));
        when(sessionRepository.findByIdAndCandidateEmailForUpdate(4L, "candidate@example.com"))
                .thenReturn(Optional.of(session));
        when(sessionRepository.save(session)).thenReturn(session);

        InterviewSession started = service.startSession(4L, "candidate@example.com");

        assertEquals(SessionStatus.IN_PROGRESS, started.getStatus());
        assertNotNull(started.getStartedAt());
        assertEquals(started.getStartedAt().plusMinutes(45), started.getExpiresAt());
        verify(sessionRepository).save(session);
    }

    @Test
    void preservesImmediateStartForCreatedSessions() {
        InterviewSession session = new InterviewSession();
        session.setStatus(SessionStatus.CREATED);
        session.setDurationMinutes(30);
        when(sessionRepository.findByIdAndCandidateEmailForUpdate(4L, "candidate@example.com"))
                .thenReturn(Optional.of(session));
        when(sessionRepository.save(session)).thenReturn(session);

        assertEquals(
                SessionStatus.IN_PROGRESS,
                service.startSession(4L, "candidate@example.com").getStatus()
        );
    }

    @Test
    void rejectsStartingBeforeAvailability() {
        InterviewSession session = new InterviewSession();
        session.setStatus(SessionStatus.SCHEDULED);
        session.setAvailableAt(LocalDateTime.now().plusMinutes(10));
        when(sessionRepository.findByIdAndCandidateEmailForUpdate(4L, "candidate@example.com"))
                .thenReturn(Optional.of(session));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.startSession(4L, "candidate@example.com")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(SessionStatus.SCHEDULED, session.getStatus());
        verify(sessionRepository, never()).save(any(InterviewSession.class));
    }

    @Test
    void rejectsStartingAfterAvailabilityWindowCloses() {
        InterviewSession session = new InterviewSession();
        session.setStatus(SessionStatus.SCHEDULED);
        session.setAvailableAt(LocalDateTime.now().minusMinutes(10));
        session.setScheduledEndAt(LocalDateTime.now().minusMinutes(1));
        when(sessionRepository.findByIdAndCandidateEmailForUpdate(4L, "candidate@example.com"))
                .thenReturn(Optional.of(session));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.startSession(4L, "candidate@example.com")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(sessionRepository, never()).save(any(InterviewSession.class));
    }

    @Test
    void refusesToRestartTerminalOrActiveSessions() {
        for (SessionStatus status : new SessionStatus[]{
                SessionStatus.IN_PROGRESS,
                SessionStatus.COMPLETED,
                SessionStatus.CANCELLED,
                SessionStatus.TIMED_OUT
        }) {
            InterviewSession session = new InterviewSession();
            session.setStatus(status);
            when(sessionRepository.findByIdAndCandidateEmailForUpdate(4L, "candidate@example.com"))
                    .thenReturn(Optional.of(session));

            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> service.startSession(4L, "candidate@example.com")
            );

            assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
            verify(sessionRepository, never()).save(any(InterviewSession.class));
        }
    }
}
