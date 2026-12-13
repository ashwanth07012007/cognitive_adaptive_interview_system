package com.cognitiveinterviewer.admin;

import com.cognitiveinterviewer.question.dto.QuestionResponse;
import com.cognitiveinterviewer.question.entity.Question;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/questions")
@PreAuthorize("hasRole('ADMIN')")
public class AdminQuestionController {

    private final OllamaQuestionGenerator generator;

    public AdminQuestionController(OllamaQuestionGenerator generator) {
        this.generator = generator;
    }

    @PostMapping("/generate")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse generate(@Valid @RequestBody GenerateQuestionRequest request) {
        Question question = generator.generate(
                request.category(),
                request.difficulty(),
                request.timeLimitMinutes() == null ? 30 : request.timeLimitMinutes()
        );
        return QuestionResponse.from(question);
    }
}
