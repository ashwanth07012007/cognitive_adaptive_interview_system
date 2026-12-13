package com.cognitiveinterviewer.behavior.service;

import com.cognitiveinterviewer.behavior.dto.AdaptiveScoreResponse;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionMetrics;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionAdaptiveStateRepository;
import com.cognitiveinterviewer.behavior.repository.SessionQuestionMetricsRepository;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.entity.SessionQuestion;
import com.cognitiveinterviewer.interview.entity.SessionStatus;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cognitiveinterviewer.behavior.repository.CandidateBehaviorBaselineRepository;
import com.cognitiveinterviewer.behavior.entity.AdaptiveTransition;
import com.cognitiveinterviewer.behavior.repository.AdaptiveTransitionRepository;

@Service
public class AdaptiveScoringService {

    private final InterviewSessionRepository sessionRepository;
    private final SessionQuestionMetricsRepository metricsRepository;
    private final SessionQuestionAdaptiveStateRepository stateRepository;
    private final BehaviorScoreCalculator scoreCalculator;
    private final AdaptiveDecisionEngine decisionEngine;
    private final CandidateBehaviorBaselineRepository baselineRepository;
    private final AdaptiveTransitionRepository transitionRepository;

    public AdaptiveScoringService(
            InterviewSessionRepository sessionRepository,
            SessionQuestionMetricsRepository metricsRepository,
            SessionQuestionAdaptiveStateRepository stateRepository,
            CandidateBehaviorBaselineRepository baselineRepository,
            BehaviorScoreCalculator scoreCalculator,
            AdaptiveDecisionEngine decisionEngine,
            AdaptiveTransitionRepository transitionRepository
    ) {
        this.sessionRepository = sessionRepository;
        this.metricsRepository = metricsRepository;
        this.stateRepository = stateRepository;
        this.baselineRepository = baselineRepository;
        this.scoreCalculator = scoreCalculator;
        this.decisionEngine = decisionEngine;
        this.transitionRepository = transitionRepository;
    }

    @Transactional
    public AdaptiveScoreResponse calculateScore(
            Long sessionId,
            Long sessionQuestionId,
            String candidateEmail
    ) {
        InterviewSession session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, candidateEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Interview session not found"
                ));

        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Interview session is not in progress"
            );
        }
        if (session.getExpiresAt() != null
                && java.time.LocalDateTime.now().isAfter(session.getExpiresAt())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Interview time has expired"
            );
        }

        SessionQuestion sessionQuestion = session.getSessionQuestions()
                .stream()
                .filter(question -> question.getId().equals(sessionQuestionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question does not belong to this session"
                ));

        SessionQuestionMetrics metrics = metricsRepository
                .findBySessionQuestion_Id(sessionQuestionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Behavior metrics not found"
                ));

        SessionQuestionAdaptiveState state = stateRepository
                .findBySessionQuestion_Id(sessionQuestionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Adaptive state not found"
                ));

        var question = sessionQuestion.getQuestion();

        var baseline = baselineRepository
                .findByCandidate_IdAndCategoryAndDifficulty(
                        session.getCandidate().getId(),
                        question.getCategory(),
                        question.getDifficulty()
                )
                .orElse(null);

        BehaviorScoreCalculator.BehaviorScore score =
                scoreCalculator.calculate(metrics, baseline);

        int historicalScore = (int) Math.round(score.totalScore());

        int progressScore = (int) Math.round(score.progressScore());

        int struggleScore = Math.max(
                0,
                historicalScore - progressScore
        );

        int accepted = metrics.getAcceptedAttemptCount();
        int unsuccessful = metrics.getUnsuccessfulAttemptCount();
        int lastPassed = metrics.getLastAttemptPassedTestCases();
        int lastTotal = metrics.getLastAttemptTotalTestCases();

        if (accepted > 0) {
            struggleScore = Math.max(0, struggleScore - 25);
        } else if (lastTotal > 0 && lastPassed > 0) {
            double partialRatio = (double) lastPassed / lastTotal;
            if (partialRatio >= 0.5) {
                struggleScore = Math.max(0, struggleScore - 10);
            }
        }

        if (unsuccessful >= 2) {
            struggleScore = Math.min(100, struggleScore + 15);
        }
        if (metrics.getInactivityMs() >= 60000) {
            struggleScore = Math.min(100, struggleScore + 20);
        }

        state.setStruggleScore(struggleScore);

// Determine the next adaptive mode.
        var currentMode = state.getCurrentMode();

        var now = java.time.LocalDateTime.now();

        var nextMode = decisionEngine.decideNextMode(
                currentMode,
                struggleScore,
                state.getLastTransitionAt(),
                now
        );

// Update state only when a transition occurs.
        if (nextMode != currentMode) {

            AdaptiveTransition transition = new AdaptiveTransition();
            transition.setSessionQuestion(sessionQuestion);
            transition.setFromMode(currentMode);
            transition.setToMode(nextMode);
            transition.setStruggleScore(struggleScore);
            transitionRepository.save(transition);

            state.setCurrentMode(nextMode);
            state.setLastTransitionAt(now);

            // Count only entries into COACHING.
            if (nextMode == com.cognitiveinterviewer.behavior.entity.AdaptiveMode.COACHING) {
                state.setCoachingTransitionCount(
                        state.getCoachingTransitionCount() + 1
                );
            }
        }

        stateRepository.save(state);

        return new AdaptiveScoreResponse(
                sessionQuestionId,
                score.pauseScore(),
                score.deletionScore(),
                score.editingScore(),
                score.hintScore(),
                score.totalScore(),
                struggleScore,
                state.getCurrentMode().name()
        );
    }
}