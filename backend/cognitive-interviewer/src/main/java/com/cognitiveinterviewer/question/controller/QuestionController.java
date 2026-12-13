package com.cognitiveinterviewer.question.controller;

import com.cognitiveinterviewer.question.dto.QuestionRequest;
import com.cognitiveinterviewer.question.dto.QuestionResponse;
import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.service.QuestionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping
    public List<QuestionResponse> getQuestions(
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) Difficulty difficulty
    ) {

        return questionService.getQuestions(category, difficulty)
                .stream()
                .map(QuestionResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public QuestionResponse getQuestion(@PathVariable Long id) {

        return QuestionResponse.from(
                questionService.getQuestionById(id)
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public QuestionResponse createQuestion(
            @Valid @RequestBody QuestionRequest request
    ) {

        return QuestionResponse.from(
                questionService.createQuestion(request)
        );
    }

    @PatchMapping("/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void deactivateQuestion(@PathVariable Long id) {

        questionService.deactivateQuestion(id);
    }
}