package com.cognitiveinterviewer.interview.controller;

import com.cognitiveinterviewer.interview.dto.CreateSessionRequest;
import com.cognitiveinterviewer.interview.dto.InterviewSessionResponse;
import com.cognitiveinterviewer.interview.entity.InterviewSession;
import com.cognitiveinterviewer.interview.service.InterviewSessionService;
import com.cognitiveinterviewer.interview.dto.PerformanceReportDto;
import com.cognitiveinterviewer.interview.dto.UpdateSessionRequest;
import com.cognitiveinterviewer.interview.service.PerformanceReportService;
import org.springframework.security.access.prepost.PreAuthorize;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/interviews")
public class InterviewSessionController {

    private final InterviewSessionService sessionService;
    private final PerformanceReportService reportService;

    public InterviewSessionController(
            InterviewSessionService sessionService,
            PerformanceReportService reportService
    ) {
        this.sessionService = sessionService;
        this.reportService = reportService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public List<InterviewSessionResponse> createSession(
            @Valid @RequestBody CreateSessionRequest request
    ) {
        return sessionService.createSessions(request)
                .stream()
                .map(InterviewSessionResponse::from)
                .toList();
    }

    @GetMapping
    public List<InterviewSessionResponse> getMySessions(
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return sessionService.getMySessions(userDetails.getUsername())
                .stream()
                .map(InterviewSessionResponse::from)
                .toList();
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public List<InterviewSessionResponse> getAllSessions() {
        return sessionService.getAllSessions()
                .stream()
                .map(InterviewSessionResponse::from)
                .toList();
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public InterviewSessionResponse cancelSession(@PathVariable Long id) {
        return InterviewSessionResponse.from(sessionService.cancelSession(id));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public InterviewSessionResponse updateSession(
            @PathVariable Long id,
            @Valid @RequestBody UpdateSessionRequest request
    ) {
        return InterviewSessionResponse.from(sessionService.updateSession(id, request));
    }

    @GetMapping("/{id}")
    public InterviewSessionResponse getSession(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return InterviewSessionResponse.from(
                sessionService.getSession(
                        id,
                        userDetails.getUsername()
                )
        );
    }

    @PatchMapping("/{id}/start")
    public InterviewSessionResponse startSession(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return InterviewSessionResponse.from(
                sessionService.startSession(
                        id,
                        userDetails.getUsername()
                )
        );
    }

    @PatchMapping("/{id}/complete")
    public InterviewSessionResponse completeSession(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return InterviewSessionResponse.from(
                sessionService.completeSession(
                        id,
                        userDetails.getUsername()
                )
        );
    }

    @GetMapping("/{id}/report")
    public PerformanceReportDto getReport(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return reportService.generate(id, userDetails.getUsername());
    }

    @GetMapping("/{id}/admin-report")
    @PreAuthorize("hasRole('ADMIN')")
    public PerformanceReportDto getAdminReport(@PathVariable Long id) {
        return reportService.generateForAdmin(id);
    }
}