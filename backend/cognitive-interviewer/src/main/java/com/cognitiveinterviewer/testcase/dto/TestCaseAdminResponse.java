
package com.cognitiveinterviewer.testcase.dto;

import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;

public record TestCaseAdminResponse(
        Long id,
        Long questionId,
        String inputData,
        String expectedOutput,
        TestCaseVisibility visibility,
        Integer sequenceOrder,
        boolean active
) {

    public static TestCaseAdminResponse from(
            QuestionTestCase testCase
    ) {
        return new TestCaseAdminResponse(
                testCase.getId(),
                testCase.getQuestion().getId(),
                testCase.getInputData(),
                testCase.getExpectedOutput(),
                testCase.getVisibility(),
                testCase.getSequenceOrder(),
                testCase.isActive()
        );
    }
}
