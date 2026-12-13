package com.cognitiveinterviewer.question.service;

import com.cognitiveinterviewer.question.dto.QuestionRequest;
import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.ExecutionType;
import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.question.repository.QuestionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QuestionService {

    private final QuestionRepository questionRepository;

    public QuestionService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    public List<Question> getQuestions(
            Category category,
            Difficulty difficulty
    ) {

        if (category != null && difficulty != null) {
            return questionRepository
                    .findByActiveTrueAndCategoryAndDifficulty(category, difficulty);
        }

        if (category != null) {
            return questionRepository.findByActiveTrueAndCategory(category);
        }

        if (difficulty != null) {
            return questionRepository.findByActiveTrueAndDifficulty(difficulty);
        }

        return questionRepository.findByActiveTrue();
    }

    public Question getQuestionById(Long id) {

        Question question = questionRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Question not found: " + id));

        if (!question.isActive()) {
            throw new RuntimeException("Question is inactive");
        }

        return question;
    }

    @Transactional
    public Question createQuestion(QuestionRequest request) {

        Question question = new Question();

        question.setTitle(request.title());
        question.setDescription(request.description());
        question.setCategory(request.category());
        question.setDifficulty(request.difficulty());
        question.setExpectedLanguage(request.expectedLanguage());
        question.setConstraints(request.constraints());
        question.setExamples(request.examples());
        question.setTimeLimitMinutes(request.timeLimitMinutes());
        question.setStarterCode(request.starterCode());
        question.setSqlMetadata(request.sqlMetadata());
        question.setExecutionType(request.executionType() == null
                ? (request.category() == Category.SQL ? ExecutionType.SQL : ExecutionType.STDIN)
                : request.executionType());
        question.setRequiredClassName(request.requiredClassName() == null
                && request.category() == Category.DSA
                ? "Main" : request.requiredClassName());
        question.setMethodName(request.methodName());
        question.setParameterTypesJson(request.parameterTypesJson());
        question.setReturnType(request.returnType());

        return questionRepository.save(question);
    }

    @Transactional
    public void deactivateQuestion(Long id) {

        Question question = questionRepository.findById(id)
                .orElseThrow(() ->
                        new RuntimeException("Question not found: " + id));

        question.setActive(false);

        questionRepository.save(question);
    }
}