package com.cognitiveinterviewer.interview.service;

import com.cognitiveinterviewer.interview.dto.CreateSessionRequest;
import com.cognitiveinterviewer.interview.dto.UpdateSessionRequest;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;

import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.question.repository.QuestionRepository;

import com.cognitiveinterviewer.user.entity.User;
import com.cognitiveinterviewer.user.repository.UserRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import com.cognitiveinterviewer.interview.entity.CompletionReason;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class InterviewSessionService {

    private final InterviewSessionRepository sessionRepository;
    private final QuestionRepository questionRepository;
    private final UserRepository userRepository;
    private final SessionQuestionAdaptiveStateRepository adaptiveStateRepository;

    public InterviewSessionService(
            InterviewSessionRepository sessionRepository,
            QuestionRepository questionRepository,
            UserRepository userRepository,
            SessionQuestionAdaptiveStateRepository adaptiveStateRepository
    ) {
        this.sessionRepository = sessionRepository;
        this.questionRepository = questionRepository;
        this.userRepository = userRepository;
        this.adaptiveStateRepository = adaptiveStateRepository;
    }

    @Transactional
    public List<InterviewSession> createSessions(CreateSessionRequest request) {
        if (request.candidateIds() == null || request.candidateIds().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one candidate is required");
        }

        List<Long> questionIds = request.questionIds();
        if (new HashSet<>(questionIds).size() != questionIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate question IDs are not allowed");
        }
        List<Question> questions = questionRepository.findAllById(questionIds);
        Map<Long, Question> questionMap = new HashMap<>();
        for (Question question : questions) {
            if (!question.isActive()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An inactive question was selected");
            }
            questionMap.put(question.getId(), question);
        }
        if (questionMap.size() != questionIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more questions do not exist");
        }

        if (request.availableAt() != null
                && request.scheduledEndAt() != null
                && request.scheduledEndAt().isBefore(request.availableAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scheduled end is before availability");
        }

        List<InterviewSession> sessions = new ArrayList<>();
        for (Long candidateId : new HashSet<>(request.candidateIds())) {
            User candidate = userRepository.findById(candidateId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found"));
            if (candidate.getRole() != com.cognitiveinterviewer.user.entity.Role.CANDIDATE) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only registered candidates can be assigned");
            }

            InterviewSession session = new InterviewSession();
            session.setCandidate(candidate);
            session.setTitle(request.title().trim());
            session.setDescription(request.description() == null ? null : request.description().trim());
            session.setDurationMinutes(request.durationMinutes());
            session.setAvailableAt(request.availableAt());
            session.setScheduledEndAt(request.scheduledEndAt());
            session.setPublished(request.publish() == null || request.publish());
            session.setStatus(session.isPublished()
                    ? (request.availableAt() == null ? SessionStatus.CREATED : SessionStatus.SCHEDULED)
                    : SessionStatus.CREATED);

            for (int i = 0; i < questionIds.size(); i++) {
                session.addQuestion(new SessionQuestion(questionMap.get(questionIds.get(i)), i + 1));
            }
            sessions.add(sessionRepository.save(session));
        }
        return sessions;
    }

    @Transactional(readOnly = true)
    public List<InterviewSession> getMySessions(String email) {
        return sessionRepository
                .findByCandidate_EmailAndPublishedTrueOrderByCreatedAtDesc(email);
    }

    @Transactional(readOnly = true)
    public List<InterviewSession> getAllSessions() {
        return sessionRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public InterviewSession getSession(Long id, String email) {

        return sessionRepository.findByIdAndCandidate_EmailAndPublishedTrue(id, email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview session not found"
                ));
    }

    @Transactional
    public InterviewSession startSession(Long id, String email) {

        InterviewSession session = sessionRepository
                .findByIdAndCandidateEmailForUpdate(id, email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview session not found"
                ));

        if (session.getStatus() != SessionStatus.CREATED
                && session.getStatus() != SessionStatus.SCHEDULED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only created or scheduled sessions can be started"
            );
        }

        LocalDateTime now = LocalDateTime.now();
        if (session.getAvailableAt() != null && now.isBefore(session.getAvailableAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This interview is not available yet");
        }
        if (session.getScheduledEndAt() != null && now.isAfter(session.getScheduledEndAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This interview is no longer available");
        }

        session.setStatus(SessionStatus.IN_PROGRESS);
        session.setStartedAt(now);
        session.setExpiresAt(now.plusMinutes(session.getDurationMinutes()));

        return sessionRepository.save(session);
    }

    @Transactional
    public InterviewSession completeSession(Long id, String email) {

        InterviewSession session = getSession(id, email);

        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only IN_PROGRESS sessions can be completed"
            );
        }

        session.setStatus(SessionStatus.COMPLETED);
        session.setCompletedAt(LocalDateTime.now());
        session.setCompletionReason(CompletionReason.CANDIDATE);

        for (SessionQuestion sessionQuestion : session.getSessionQuestions()) {
            adaptiveStateRepository
                    .findBySessionQuestion_Id(sessionQuestion.getId())
                    .ifPresent(state -> {
                        state.setCurrentMode(AdaptiveMode.COMPLETED);
                        adaptiveStateRepository.save(state);
                    });
        }

        return sessionRepository.save(session);
    }

    @Transactional
    public InterviewSession cancelSession(Long id) {
        InterviewSession session = sessionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Interview session not found"));
        if (session.getStatus() == SessionStatus.IN_PROGRESS
                || session.getStatus() == SessionStatus.COMPLETED
                || session.getStatus() == SessionStatus.TIMED_OUT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This interview cannot be cancelled");
        }
        session.setStatus(SessionStatus.CANCELLED);
        session.setCompletionReason(CompletionReason.ADMIN);
        session.setCompletedAt(LocalDateTime.now());
        return sessionRepository.save(session);
    }

    @Transactional
    public InterviewSession updateSession(Long id, UpdateSessionRequest request) {
        InterviewSession session = sessionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Interview session not found"));
        if (session.getStatus() != SessionStatus.CREATED
                && session.getStatus() != SessionStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only created or scheduled interviews can be edited");
        }
        if (request.availableAt() != null
                && request.scheduledEndAt() != null
                && request.scheduledEndAt().isBefore(request.availableAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Scheduled end is before availability");
        }

        session.setTitle(request.title().trim());
        if (request.description() != null) {
            session.setDescription(request.description().trim());
        }
        session.setDurationMinutes(request.durationMinutes());
        session.setAvailableAt(request.availableAt());
        session.setScheduledEndAt(request.scheduledEndAt());
        if (request.publish() != null) {
            session.setPublished(request.publish());
        }
        session.setStatus(!session.isPublished()
                ? SessionStatus.CREATED
                : (request.availableAt() == null ? SessionStatus.CREATED : SessionStatus.SCHEDULED));

        if (request.questionIds() != null) {
            if (new HashSet<>(request.questionIds()).size() != request.questionIds().size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate question IDs are not allowed");
            }
            Map<Long, Question> questionMap = new HashMap<>();
            for (Question question : questionRepository.findAllById(request.questionIds())) {
                if (!question.isActive()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An inactive question was selected");
                }
                questionMap.put(question.getId(), question);
            }
            if (questionMap.size() != request.questionIds().size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more questions do not exist");
            }
            session.getSessionQuestions().clear();
            for (int i = 0; i < request.questionIds().size(); i++) {
                session.addQuestion(new SessionQuestion(
                        questionMap.get(request.questionIds().get(i)), i + 1));
            }
        }
        return sessionRepository.save(session);
    }

    @Transactional
    public void expireTimedOutSessions() {
        LocalDateTime now = LocalDateTime.now();
        for (InterviewSession session : sessionRepository.findAll()) {
            if (session.getStatus() == SessionStatus.IN_PROGRESS
                    && session.getExpiresAt() != null
                    && now.isAfter(session.getExpiresAt())) {
                session.setStatus(SessionStatus.TIMED_OUT);
                session.setCompletedAt(now);
                session.setCompletionReason(CompletionReason.TIMEOUT);
                for (SessionQuestion sessionQuestion : session.getSessionQuestions()) {
                    adaptiveStateRepository
                            .findBySessionQuestion_Id(sessionQuestion.getId())
                            .ifPresent(state -> {
                                state.setCurrentMode(AdaptiveMode.COMPLETED);
                                adaptiveStateRepository.save(state);
                            });
                }
                sessionRepository.save(session);
            }
        }
    }
}