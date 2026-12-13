
package com.cognitiveinterviewer.behavior.controller;

import com.cognitiveinterviewer.behavior.dto.AdaptiveStateResponse;
import com.cognitiveinterviewer.behavior.entity.SessionQuestionAdaptiveState;
import com.cognitiveinterviewer.behavior.service.AdaptiveStateService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interviews")
public class AdaptiveStateController {

    private final AdaptiveStateService adaptiveStateService;

    public AdaptiveStateController(
            AdaptiveStateService adaptiveStateService
    ) {
        this.adaptiveStateService = adaptiveStateService;
    }

    @PostMapping("/{sessionId}/questions/{sessionQuestionId}/adaptive-state")
    public ResponseEntity<AdaptiveStateResponse> getAdaptiveState(
            @PathVariable Long sessionId,
            @PathVariable Long sessionQuestionId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        SessionQuestionAdaptiveState state =
                adaptiveStateService.getOrCreateState(
                        sessionId,
                        sessionQuestionId,
                        userDetails.getUsername()
                );

        return ResponseEntity.ok(
                AdaptiveStateResponse.from(state)
        );
    }
}
