package com.cognitiveinterviewer.execution.dto;

import java.util.List;

public record CodeExecutionResponse(

        ExecutionStatus status,

        int passedTestCases,

        int totalTestCases,

        long executionTimeMs,

        String compilationError,

        List<TestCaseExecutionResult> testResults

) {
}