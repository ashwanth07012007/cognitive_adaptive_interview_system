package com.cognitiveinterviewer.behavior.controller;

import com.cognitiveinterviewer.behavior.dto.AdaptiveScoreResponse;
import com.cognitiveinterviewer.behavior.service.AdaptiveScoringService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interviews")
public class AdaptiveScoringController {

    private final AdaptiveScoringService scoringService;

    public AdaptiveScoringController(AdaptiveScoringService scoringService) {
        this.scoringService = scoringService;
    }

    @PostMapping("/{sessionId}/questions/{sessionQuestionId}/adaptive-score")
    public AdaptiveScoreResponse calculateScore(
            @PathVariable Long sessionId,
            @PathVariable Long sessionQuestionId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return scoringService.calculateScore(
                sessionId,
                sessionQuestionId,
                userDetails.getUsername()
        );
    }
}