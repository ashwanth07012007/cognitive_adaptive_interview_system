
package com.cognitiveinterviewer.testcase.dto;

import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;

public record PublicTestCaseResponse(
        Long id,
        String inputData,
        String expectedOutput,
        Integer sequenceOrder
) {

    public static PublicTestCaseResponse from(
            QuestionTestCase testCase
    ) {
        return new PublicTestCaseResponse(
                testCase.getId(),
                testCase.getInputData(),
                testCase.getExpectedOutput(),
                testCase.getSequenceOrder()
        );
    }
}
