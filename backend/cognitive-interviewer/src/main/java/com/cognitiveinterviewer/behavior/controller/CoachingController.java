
package com.cognitiveinterviewer.behavior.controller;

import com.cognitiveinterviewer.behavior.dto.CoachingRequest;
import com.cognitiveinterviewer.behavior.dto.CoachingResponse;
import com.cognitiveinterviewer.behavior.service.CoachingService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interviews")
public class CoachingController {

    private final CoachingService coachingService;

    public CoachingController(CoachingService coachingService) {
        this.coachingService = coachingService;
    }

    @PostMapping("/{sessionId}/questions/{sessionQuestionId}/hint")
    public CoachingResponse getNextHint(
            @PathVariable Long sessionId,
            @PathVariable Long sessionQuestionId,
            @Valid @RequestBody(required = false) CoachingRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return coachingService.getNextHint(
                sessionId,
                sessionQuestionId,
                userDetails.getUsername(),
                request
        );
    }
}
