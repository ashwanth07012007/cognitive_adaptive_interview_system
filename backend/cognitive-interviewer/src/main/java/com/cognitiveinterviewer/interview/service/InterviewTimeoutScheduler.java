package com.cognitiveinterviewer.interview.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class InterviewTimeoutScheduler {

    private final InterviewSessionService sessionService;

    public InterviewTimeoutScheduler(InterviewSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Scheduled(fixedDelay = 15000)
    public void expireInterviews() {
        sessionService.expireTimedOutSessions();
    }
}
