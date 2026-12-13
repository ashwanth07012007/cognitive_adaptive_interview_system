
package com.cognitiveinterviewer.testcase.dto;

import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;

import jakarta.validation.constraints.*;

public record CreateTestCaseRequest(

        @NotBlank
        String inputData,

        @NotBlank
        String expectedOutput,

        @NotNull
        TestCaseVisibility visibility,

        @NotNull
        @Min(1)
        Integer sequenceOrder

) {}
