package com.cognitiveinterviewer.execution.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CodeExecutionRequest(

        @NotBlank(message = "Source code cannot be empty")
        @Size(
                max = 50000,
                message = "Source code exceeds the maximum allowed size"
        )
        String sourceCode

) {
}