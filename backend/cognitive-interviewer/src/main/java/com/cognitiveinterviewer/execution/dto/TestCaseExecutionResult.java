package com.cognitiveinterviewer.execution.dto;

import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;

public record TestCaseExecutionResult(

        Integer sequenceOrder,

        TestCaseVisibility visibility,

        boolean passed,

        String input,

        String expectedOutput,

        String actualOutput

) {
}