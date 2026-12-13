package com.cognitiveinterviewer.execution.runner;

import com.cognitiveinterviewer.question.entity.ExecutionType;
import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JavaExecutionPipelineTest {

    private final JavaCompilerRunner compilerRunner = new JavaCompilerRunner();
    private final JavaProgramRunner programRunner = new JavaProgramRunner();
    private final JavaWorkspaceManager workspaceManager = new JavaWorkspaceManager();
    private final JavaTestCaseEvaluator evaluator =
            new JavaTestCaseEvaluator(programRunner, new ObjectMapper());

    @Test
    void shouldCompileAndExecuteJavaProgram() throws Exception {
        Path workspace = workspaceManager.createWorkspace();
        try {
            String sourceCode = """
                    import java.util.Scanner;

                    public class Main {
                        public static void main(String[] args) {
                            Scanner sc = new Scanner(System.in);
                            int a = sc.nextInt();
                            int b = sc.nextInt();
                            System.out.println(a + b);
                        }
                    }
                    """;
            var compilation = compilerRunner.compile(workspace, sourceCode);
            assertTrue(compilation.successful(), "Compilation failed: " + compilation.output());
            assertFalse(compilation.timedOut());
            assertTrue(Files.exists(workspace.resolve("Main.class")));

            var execution = programRunner.execute(workspace, "10\n20\n");
            assertFalse(execution.timedOut(), "Program exceeded execution timeout");
            assertFalse(execution.outputLimitExceeded(), "Program exceeded output limit");
            assertEquals(0, execution.exitCode(), "Program failed: " + execution.standardError());
            assertEquals("30", execution.standardOutput().trim());
            assertTrue(execution.executionTimeMs() >= 0);
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }
        assertFalse(Files.exists(workspace), "Temporary workspace was not deleted");
    }

    @Test
    void shouldRunMethodQuestionAgainstPublicAndHiddenCases() throws Exception {
        Path workspace = workspaceManager.createWorkspace();
        try {
            Question question = methodQuestion("boolean");
            List<QuestionTestCase> cases = List.of(
                    methodCase(1, TestCaseVisibility.PUBLIC,
                            "[\"payload\",[1,2],[1,2]]", "true"),
                    methodCase(2, TestCaseVisibility.PUBLIC,
                            "[\"payload\",[1,2],[2,1]]", "false"),
                    methodCase(3, TestCaseVisibility.HIDDEN,
                            "[\"\",[],[]]", "true"),
                    methodCase(4, TestCaseVisibility.HIDDEN,
                            "[\"different\",[1],[2]]", "false")
            );
            String sourceCode = """
                    import java.util.Arrays;

                    public class Solution {
                        public boolean verifySignature(
                                String message,
                                int[] publicKey,
                                int[] signature) {
                            return message != null
                                    && Arrays.equals(publicKey, signature);
                        }
                    }
                    """;

            var compilation = compilerRunner.compileMethod(
                    workspace,
                    sourceCode,
                    question.getRequiredClassName(),
                    evaluator.buildMethodHarness(question, cases)
            );
            assertTrue(compilation.successful(), compilation.output());
            assertTrue(Files.exists(workspace.resolve("Solution.class")));
            assertTrue(Files.exists(workspace.resolve("Main.class")));
            assertFalse(
                    Files.readString(workspace.resolve("Main.java")).contains("different"),
                    "Hidden test inputs must not be embedded in the harness source"
            );

            var evaluation = evaluator.evaluateMethod(workspace, cases, question);
            assertFalse(evaluation.timedOut());
            assertFalse(evaluation.runtimeError());
            assertEquals(4, evaluation.totalTestCases());
            assertEquals(4, evaluation.passedTestCases());
            assertEquals(2, evaluation.testResults().size());
            assertEquals(List.of(1, 2), evaluation.testResults().stream()
                    .map(result -> result.sequenceOrder())
                    .toList());
            assertTrue(evaluation.testResults().stream()
                    .allMatch(result -> !result.input().contains("different")));
            assertEquals("true", evaluation.testResults().get(0).actualOutput());
            assertEquals("false", evaluation.testResults().get(1).actualOutput());
            assertEquals("false", evaluation.testResults().get(1).expectedOutput());
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }
    }

    @Test
    void shouldReportMethodCompilationErrorsAndWrongAnswers() throws Exception {
        Path workspace = workspaceManager.createWorkspace();
        try {
            Question question = methodQuestion("boolean");
            List<QuestionTestCase> cases = List.of(methodCase(
                    1, TestCaseVisibility.PUBLIC,
                    "[\"payload\",[1],[1]]", "false"));
            var compilation = compilerRunner.compileMethod(
                    workspace,
                    "public class Solution { public boolean verifySignature(String message, int[] key, int[] sig) { return ; } }",
                    question.getRequiredClassName(),
                    evaluator.buildMethodHarness(question, cases)
            );
            assertFalse(compilation.successful());
            assertFalse(compilation.output().isBlank());
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }

        workspace = workspaceManager.createWorkspace();
        try {
            Question question = methodQuestion("boolean");
            List<QuestionTestCase> cases = List.of(methodCase(
                    1, TestCaseVisibility.PUBLIC,
                    "[\"payload\",[1],[1]]", "false"));
            String sourceCode = """
                    public class Solution {
                        public boolean verifySignature(
                                String message, int[] key, int[] signature) {
                            return java.util.Arrays.equals(key, signature);
                        }
                    }
                    """;
            var compilation = compilerRunner.compileMethod(
                    workspace,
                    sourceCode,
                    question.getRequiredClassName(),
                    evaluator.buildMethodHarness(question, cases)
            );
            assertTrue(compilation.successful(), compilation.output());
            var evaluation = evaluator.evaluateMethod(workspace, cases, question);
            assertEquals(0, evaluation.passedTestCases());
            assertEquals(1, evaluation.testResults().size());
            assertFalse(evaluation.testResults().get(0).passed());
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }
    }

    @Test
    void shouldPreserveStringWhitespaceAndReportRuntimeErrorsAndTimeouts() throws Exception {
        Path workspace = workspaceManager.createWorkspace();
        try {
            Question echoQuestion = new Question();
            echoQuestion.setExecutionType(ExecutionType.METHOD);
            echoQuestion.setRequiredClassName("Solution");
            echoQuestion.setMethodName("echo");
            echoQuestion.setParameterTypesJson("[\"String\"]");
            echoQuestion.setReturnType("String");
            List<QuestionTestCase> echoCases = List.of(methodCase(
                    1,
                    TestCaseVisibility.PUBLIC,
                    "[\"  keep whitespace  \"]",
                    "\"  keep whitespace  \""
            ), methodCase(
                    2,
                    TestCaseVisibility.HIDDEN,
                    "[\"hidden-input-marker\"]",
                    "\"hidden-output-marker\""
            ));
            String echoSource = """
                    public class Solution {
                        public String echo(String value) {
                            return value;
                        }
                    }
                    """;
            var echoCompilation = compilerRunner.compileMethod(
                    workspace,
                    echoSource,
                    "Solution",
                    evaluator.buildMethodHarness(echoQuestion, echoCases)
            );
            assertTrue(echoCompilation.successful(), echoCompilation.output());
            String harnessSource = Files.readString(workspace.resolve("Main.java"));
            assertFalse(harnessSource.contains("hidden-input-marker"));
            assertFalse(harnessSource.contains("hidden-output-marker"));
            var echoEvaluation = evaluator.evaluateMethod(workspace, echoCases, echoQuestion);
            assertEquals(1, echoEvaluation.passedTestCases());
            assertEquals(2, echoEvaluation.totalTestCases());
            assertEquals(1, echoEvaluation.testResults().size());
            assertEquals("  keep whitespace  ",
                    echoEvaluation.testResults().get(0).actualOutput());
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }

        workspace = workspaceManager.createWorkspace();
        try {
            Question question = new Question();
            question.setExecutionType(ExecutionType.METHOD);
            question.setRequiredClassName("Solution");
            question.setMethodName("calculate");
            question.setParameterTypesJson("[\"int\"]");
            question.setReturnType("int");
            List<QuestionTestCase> cases = List.of(methodCase(
                    1, TestCaseVisibility.PUBLIC, "[1]", "1"));
            String sourceCode = """
                    public class Solution {
                        public int calculate(int value) {
                            throw new IllegalStateException("expected test failure");
                        }
                    }
                    """;
            var compilation = compilerRunner.compileMethod(
                    workspace,
                    sourceCode,
                    "Solution",
                    evaluator.buildMethodHarness(question, cases)
            );
            assertTrue(compilation.successful(), compilation.output());
            var evaluation = evaluator.evaluateMethod(workspace, cases, question);
            assertTrue(evaluation.runtimeError());
            assertFalse(evaluation.timedOut());
            assertTrue(evaluation.testResults().get(0).actualOutput()
                    .contains("IllegalStateException"));
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }

        workspace = workspaceManager.createWorkspace();
        try {
            Question question = new Question();
            question.setExecutionType(ExecutionType.METHOD);
            question.setRequiredClassName("Solution");
            question.setMethodName("calculate");
            question.setParameterTypesJson("[\"int\"]");
            question.setReturnType("int");
            List<QuestionTestCase> cases = List.of(methodCase(
                    1, TestCaseVisibility.PUBLIC, "[1]", "1"));
            String sourceCode = """
                    public class Solution {
                        public int calculate(int value) {
                            while (true) { }
                        }
                    }
                    """;
            var compilation = compilerRunner.compileMethod(
                    workspace,
                    sourceCode,
                    "Solution",
                    evaluator.buildMethodHarness(question, cases)
            );
            assertTrue(compilation.successful(), compilation.output());
            var evaluation = evaluator.evaluateMethod(workspace, cases, question);
            assertTrue(evaluation.timedOut());
            assertEquals(0, evaluation.passedTestCases());
        } finally {
            workspaceManager.deleteWorkspace(workspace);
        }
    }

    private Question methodQuestion(String returnType) {
        Question question = new Question();
        question.setExecutionType(ExecutionType.METHOD);
        question.setRequiredClassName("Solution");
        question.setMethodName("verifySignature");
        question.setParameterTypesJson("[\"String\",\"int[]\",\"int[]\"]");
        question.setReturnType(returnType);
        return question;
    }

    private QuestionTestCase methodCase(
            int order,
            TestCaseVisibility visibility,
            String input,
            String expected
    ) {
        QuestionTestCase testCase = new QuestionTestCase();
        testCase.setSequenceOrder(order);
        testCase.setVisibility(visibility);
        testCase.setInputData(input);
        testCase.setExpectedOutput(expected);
        return testCase;
    }
}
