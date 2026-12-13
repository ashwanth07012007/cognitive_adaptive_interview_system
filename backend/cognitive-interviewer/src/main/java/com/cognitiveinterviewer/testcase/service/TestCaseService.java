
package com.cognitiveinterviewer.testcase.service;

import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.question.repository.QuestionRepository;

import com.cognitiveinterviewer.testcase.dto.*;
import com.cognitiveinterviewer.testcase.entity.*;

import com.cognitiveinterviewer.testcase.repository.QuestionTestCaseRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TestCaseService {

    private final QuestionTestCaseRepository testCaseRepository;
    private final QuestionRepository questionRepository;

    public TestCaseService(
            QuestionTestCaseRepository testCaseRepository,
            QuestionRepository questionRepository
    ) {
        this.testCaseRepository = testCaseRepository;
        this.questionRepository = questionRepository;
    }

    @Transactional
    public TestCaseAdminResponse create(
            Long questionId,
            CreateTestCaseRequest request
    ) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Question not found"
                ));

        if (!question.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot add test cases to an inactive question"
            );
        }

        boolean duplicateOrder = testCaseRepository
                .findByQuestion_IdOrderBySequenceOrderAsc(questionId)
                .stream()
                .anyMatch(testCase ->
                        testCase.getSequenceOrder()
                                .equals(request.sequenceOrder())
                );

        if (duplicateOrder) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A test case with this sequence order already exists"
            );
        }

        QuestionTestCase testCase = new QuestionTestCase();

        testCase.setQuestion(question);
        testCase.setInputData(request.inputData());
        testCase.setExpectedOutput(request.expectedOutput());
        testCase.setVisibility(request.visibility());
        testCase.setSequenceOrder(request.sequenceOrder());

        return TestCaseAdminResponse.from(
                testCaseRepository.save(testCase)
        );
    }

    @Transactional(readOnly = true)
    public List<TestCaseAdminResponse> getAllForAdmin(
            Long questionId
    ) {
        if (!questionRepository.existsById(questionId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Question not found"
            );
        }

        return testCaseRepository
                .findByQuestion_IdOrderBySequenceOrderAsc(questionId)
                .stream()
                .map(TestCaseAdminResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicTestCaseResponse> getPublicTestCases(
            Long questionId
    ) {
        if (!questionRepository.existsById(questionId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Question not found"
            );
        }

        return testCaseRepository
                .findByQuestion_IdAndActiveTrueAndVisibilityOrderBySequenceOrderAsc(
                        questionId,
                        TestCaseVisibility.PUBLIC
                )
                .stream()
                .map(PublicTestCaseResponse::from)
                .toList();
    }

    @Transactional
    public void deactivate(Long testCaseId) {
        QuestionTestCase testCase = testCaseRepository
                .findById(testCaseId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Test case not found"
                ));

        testCase.setActive(false);
    }
}
