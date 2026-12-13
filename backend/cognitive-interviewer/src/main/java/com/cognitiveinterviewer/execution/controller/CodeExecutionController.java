
package com.cognitiveinterviewer.execution.controller;

import com.cognitiveinterviewer.execution.dto.CodeExecutionRequest;
import com.cognitiveinterviewer.execution.dto.CodeExecutionResponse;
import com.cognitiveinterviewer.execution.service.JavaExecutionService;
import com.cognitiveinterviewer.user.entity.User;
import com.cognitiveinterviewer.execution.service.SqlExecutionService;
import com.cognitiveinterviewer.interview.repository.InterviewSessionRepository;
import com.cognitiveinterviewer.question.entity.Category;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/interviews")
public class CodeExecutionController {

    private final JavaExecutionService executionService;
    private final SqlExecutionService sqlExecutionService;
    private final InterviewSessionRepository sessionRepository;

    public CodeExecutionController(
            JavaExecutionService executionService,
            SqlExecutionService sqlExecutionService,
            InterviewSessionRepository sessionRepository
    ) {
        this.executionService = executionService;
        this.sqlExecutionService = sqlExecutionService;
        this.sessionRepository = sessionRepository;
    }

    @PostMapping(
            value = "/{sessionId}/questions/{sessionQuestionId}/execute",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public CodeExecutionResponse execute(
            @PathVariable Long sessionId,
            @PathVariable Long sessionQuestionId,
            @Valid @RequestBody CodeExecutionRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) throws Exception {
        var session = sessionRepository
                .findByIdAndCandidate_Email(sessionId, userDetails.getUsername())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Interview session not found"));
        var sessionQuestion = session.getSessionQuestions().stream()
                .filter(item -> item.getId().equals(sessionQuestionId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Question not found in this interview"));

        if (sessionQuestion.getQuestion().getCategory() == Category.SQL) {
            return sqlExecutionService.execute(
                    sessionId,
                    sessionQuestionId,
                    userDetails.getUsername(),
                    request.sourceCode()
            );
        }

        return executionService.execute(
                sessionId,
                sessionQuestionId,
                userDetails.getUsername(),
                request
        );
    }
}
