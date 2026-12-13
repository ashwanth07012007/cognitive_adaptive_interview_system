package com.cognitiveinterviewer.behavior.controller;

import com.cognitiveinterviewer.behavior.dto.BehaviorMetricsRequest;
import com.cognitiveinterviewer.behavior.service.BehaviorMetricsService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interviews")
public class BehaviorMetricsController {

    private final BehaviorMetricsService behaviorMetricsService;

    public BehaviorMetricsController(
            BehaviorMetricsService behaviorMetricsService) {
        this.behaviorMetricsService = behaviorMetricsService;
    }

    @PostMapping("/{sessionId}/questions/{sessionQuestionId}/metrics")
    public ResponseEntity<Void> updateMetrics(
            @PathVariable Long sessionId,
            @PathVariable Long sessionQuestionId,
            @Valid @RequestBody BehaviorMetricsRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        behaviorMetricsService.updateMetrics(
                sessionId,
                sessionQuestionId,
                userDetails.getUsername(),
                request
        );

        return ResponseEntity.noContent().build();
    }
}