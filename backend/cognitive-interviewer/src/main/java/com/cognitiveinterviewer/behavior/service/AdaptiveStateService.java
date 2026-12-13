
package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.behavior.entity.AdaptiveMode;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;

import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdaptiveStateService {

    private final InterviewSessionRepository sessionRepository;
    private final SessionQuestionAdaptiveStateRepository stateRepository;

    public AdaptiveStateService(
            InterviewSessionRepository sessionRepository,
            SessionQuestionAdaptiveStateRepository stateRepository) {

        this.sessionRepository = sessionRepository;
        this.stateRepository = stateRepository;
    }

    @Transactional
    public SessionQuestionAdaptiveState getOrCreateState(
            Long sessionId,
            Long sessionQuestionId,
            String candidateEmail) {

        // 1. Verify that the session belongs to this candidate.
        InterviewSession session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, candidateEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Interview session not found"
                ));

        // 2. Only active interviews can initialize adaptive states.
        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview session is not in progress"
            );
        }
        if (session.getExpiresAt() != null
                && java.time.LocalDateTime.now().isAfter(session.getExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Interview time has expired");
        }

        // 3. Verify that the requested question belongs to this session.
        SessionQuestion sessionQuestion = session.getSessionQuestions()
                .stream()
                .filter(item -> item.getId().equals(sessionQuestionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question does not belong to this interview session"
                ));

        // 4. Return the existing state if one has already been created.
        return stateRepository
                .findBySessionQuestion_Id(sessionQuestionId)
                .orElseGet(() -> createInitialState(sessionQuestion));
    }

    private SessionQuestionAdaptiveState createInitialState(
            SessionQuestion sessionQuestion) {

        SessionQuestionAdaptiveState state =
                new SessionQuestionAdaptiveState();

        state.setSessionQuestion(sessionQuestion);
        state.setCurrentMode(AdaptiveMode.TESTING);
        state.setStruggleScore(0);
        state.setCoachingTransitionCount(0);

        return stateRepository.save(state);
    }
}
