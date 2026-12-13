package com.cognitiveinterviewer.admin;

import com.cognitiveinterviewer.execution.runner.JavaTestCaseEvaluator;
import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.question.repository.QuestionRepository;
import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.repository.QuestionTestCaseRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OllamaQuestionGeneratorTest {

    @Test
    void shouldKeepMainClassScannerStarterAsStdinProgram() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        QuestionRepository questions = mock(QuestionRepository.class);
        QuestionTestCaseRepository testCases = mock(QuestionTestCaseRepository.class);
        JavaTestCaseEvaluator evaluator = mock(JavaTestCaseEvaluator.class);
        when(questions.findByActiveTrue()).thenReturn(List.of());
        when(questions.save(any(Question.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(evaluator.buildMethodHarness(any(Question.class), any())).thenReturn("harness");

        OllamaQuestionGenerator generator = new OllamaQuestionGenerator(
                objectMapper,
                questions,
                testCases,
                evaluator
        );
        var generated = objectMapper.readTree("""
                {
                  "title": "Modular Inverse",
                  "description": "Find the modular inverse of a and m when it exists.",
                  "constraints": "1 <= a, m <= 1000",
                  "examples": "Input: [3, 11], Output: 4",
                  "starterCode": "import java.util.*;\\npublic class Main {\\n public static void main(String[] args) { Scanner scanner = new Scanner(System.in); int a = scanner.nextInt(); int m = scanner.nextInt(); System.out.println(modInverse(a, m)); }\\n public static int modInverse(int a, int m) {\\n  // Implement this method\\n  return 0;\\n }\\n}",
                  "executionType": "METHOD",
                  "requiredClassName": "Solution",
                  "methodName": "incorrectName",
                  "parameterTypes": null,
                  "returnType": "boolean",
                  "publicTestCases": [{"input": "[3, 11]", "expectedOutput": "4"}],
                  "hiddenTestCases": [{"input": "[5, 13]", "expectedOutput": "8"}]
                }
                """);

        Question question = generator.validateAndSave(
                generated,
                Category.DSA,
                Difficulty.MEDIUM,
                30
        );

        assertEquals(
                com.cognitiveinterviewer.question.entity.ExecutionType.STDIN,
                question.getExecutionType()
        );
        assertEquals("Main", question.getRequiredClassName());
        assertEquals("[]", question.getParameterTypesJson());
        org.junit.jupiter.api.Assertions.assertTrue(
                question.getStarterCode().contains("class Main")
        );
        org.junit.jupiter.api.Assertions.assertTrue(
                question.getStarterCode().contains("new Scanner(System.in)")
        );
        org.junit.jupiter.api.Assertions.assertTrue(
                question.getStarterCode().contains("static void main")
        );
    }

    @Test
    void shouldInferMethodExecutionAndWrapDirectAggregateInputs() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        QuestionRepository questions = mock(QuestionRepository.class);
        QuestionTestCaseRepository testCases = mock(QuestionTestCaseRepository.class);
        JavaTestCaseEvaluator evaluator = mock(JavaTestCaseEvaluator.class);
        when(questions.findByActiveTrue()).thenReturn(List.of());
        when(questions.save(any(Question.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(evaluator.buildMethodHarness(any(Question.class), any())).thenReturn("harness");
        OllamaQuestionGenerator generator = new OllamaQuestionGenerator(
                objectMapper,
                questions,
                testCases,
                evaluator
        );
        var generated = objectMapper.readTree("""
                {
                  "title": "Normalize Integer Lists",
                  "description": "Return the input integer list in its original order.",
                  "constraints": "The list contains at most 100 integers.",
                  "examples": "Input: [1, 2], Output: [1, 2]",
                  "starterCode": "import java.util.*;\\npublic class Solution { public List<Integer> processList(List<Integer> values) { return values; } }",
                  "executionType": "compile-run",
                  "requiredClassName": "Solution",
                  "methodName": "processList",
                  "parameterTypes": ["List<Integer>"],
                  "returnType": "List<Integer>",
                  "publicTestCases": [{"input": "[1,2]", "expectedOutput": "[1,2]"}],
                  "hiddenTestCases": [{"input": "{\\"values\\":[3,4,5]}", "expectedOutput": "[3,4,5]"}]
                }
                """);

        Question question = generator.validateAndSave(
                generated,
                Category.DSA,
                Difficulty.EASY,
                30
        );

        assertEquals(
                com.cognitiveinterviewer.question.entity.ExecutionType.METHOD,
                question.getExecutionType()
        );
        var savedCase = forClass(QuestionTestCase.class);
        verify(testCases, org.mockito.Mockito.times(2)).save(savedCase.capture());
        assertEquals("[[1,2]]", savedCase.getAllValues().get(0).getInputData());
        assertEquals("[[3,4,5]]", savedCase.getAllValues().get(1).getInputData());
    }
}
