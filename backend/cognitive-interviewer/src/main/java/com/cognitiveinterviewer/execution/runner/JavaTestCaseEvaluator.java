package com.cognitiveinterviewer.execution.runner;

import com.cognitiveinterviewer.execution.dto.TestCaseExecutionResult;
import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class JavaTestCaseEvaluator {

    private static final Set<String> SIMPLE_TYPES = Set.of(
            "int", "long", "double", "float", "boolean", "byte", "short",
            "char", "String", "java.lang.String", "Integer",
            "java.lang.Integer", "Long", "java.lang.Long", "Double",
            "java.lang.Double", "Float", "java.lang.Float", "Boolean",
            "java.lang.Boolean", "Byte", "java.lang.Byte", "Short",
            "java.lang.Short", "Character", "java.lang.Character"
    );
    private static final Set<String> COLLECTION_TYPES = Set.of(
            "List", "java.util.List", "Collection", "java.util.Collection",
            "ArrayList", "java.util.ArrayList"
    );

    private final JavaProgramRunner programRunner;
    private final ObjectMapper objectMapper;

    public JavaTestCaseEvaluator(
            JavaProgramRunner programRunner,
            ObjectMapper objectMapper
    ) {
        this.programRunner = programRunner;
        this.objectMapper = objectMapper;
    }

    public EvaluationResult evaluate(
            Path workspace,
            List<QuestionTestCase> testCases
    ) throws IOException, InterruptedException {
        List<TestCaseExecutionResult> results = new ArrayList<>();
        int passedTestCases = 0;
        long totalExecutionTimeMs = 0;
        boolean timedOut = false;
        boolean runtimeError = false;
        boolean outputLimitExceeded = false;

        for (QuestionTestCase testCase : testCases) {
            var execution = programRunner.execute(workspace, testCase.getInputData());
            totalExecutionTimeMs += execution.executionTimeMs();
            boolean passed = execution.exitCode() == 0
                    && !execution.timedOut()
                    && !execution.outputLimitExceeded()
                    && normalize(execution.standardOutput())
                    .equals(normalize(testCase.getExpectedOutput()));
            if (passed) {
                passedTestCases++;
            }
            timedOut |= execution.timedOut();
            outputLimitExceeded |= execution.outputLimitExceeded();
            if (execution.exitCode() != 0
                    && !execution.timedOut()
                    && !execution.outputLimitExceeded()) {
                runtimeError = true;
            }

            if (testCase.getVisibility() == TestCaseVisibility.PUBLIC) {
                results.add(new TestCaseExecutionResult(
                        testCase.getSequenceOrder(),
                        testCase.getVisibility(),
                        passed,
                        testCase.getInputData(),
                        testCase.getExpectedOutput(),
                        execution.standardOutput()
                ));
            }
            if (execution.timedOut() || execution.outputLimitExceeded()) {
                break;
            }
        }

        return new EvaluationResult(
                passedTestCases,
                testCases.size(),
                totalExecutionTimeMs,
                timedOut,
                runtimeError,
                outputLimitExceeded,
                results
        );
    }

    public String buildMethodHarness(
            Question question,
            List<QuestionTestCase> testCases
    ) throws IOException {
        String className = question.getRequiredClassName();
        String methodName = question.getMethodName();
        String returnType = normalizeType(question.getReturnType());
        List<String> parameterTypes = readParameterTypes(question);

        if (!className.matches("[A-Za-z_$][A-Za-z0-9_$]*")
                || "Main".equals(className)
                || methodName == null
                || !methodName.matches("[A-Za-z_$][A-Za-z0-9_$]*")
                || !isSupportedType(returnType)
                || parameterTypes.stream().anyMatch(type -> !isSupportedType(type))) {
            throw new IllegalArgumentException("Invalid method execution metadata");
        }

        StringBuilder harness = new StringBuilder("""
                import java.lang.reflect.Array;
                import java.util.Scanner;

                public class Main {
                    public static void main(String[] args) {
                        Scanner scanner = new Scanner(System.in);
                        int testIndex = scanner.nextInt();
                        %s candidate = new %s();
                        switch (testIndex) {
                """.formatted(className, className));
        Map<String, String> readerMethods = new LinkedHashMap<>();

        for (int index = 0; index < testCases.size(); index++) {
            QuestionTestCase testCase = testCases.get(index);
            JsonNode arguments = objectMapper.readTree(testCase.getInputData());
            if (!arguments.isArray() || arguments.size() != parameterTypes.size()) {
                throw new IllegalArgumentException(
                        "Method test case " + (index + 1)
                                + " must contain one JSON argument for each parameter");
            }
            List<String> expressions = new ArrayList<>();
            for (int argumentIndex = 0; argumentIndex < parameterTypes.size(); argumentIndex++) {
                String parameterType = parameterTypes.get(argumentIndex);
                toJavaExpression(arguments.get(argumentIndex), parameterType);
                expressions.add(readExpression(parameterType, readerMethods));
            }
            String invocation = "candidate." + methodName + "("
                    + String.join(", ", expressions) + ")";
            normalizeExpected(testCase.getExpectedOutput(), returnType);
            harness.append("            case ").append(index).append(":\n");
            if ("void".equals(returnType)) {
                harness.append("                ").append(invocation).append(";\n")
                        .append("                printResult(\"null\");\n");
            } else {
                harness.append("                printResult(normalize(")
                        .append(invocation).append("));\n");
            }
            harness.append("                break;\n");
        }

        harness.append("""
                            default:
                                throw new IllegalArgumentException("Unknown test case");
                        }
                    }
                """);
        harness.append(methodReaderHelpers());
        readerMethods.values().forEach(harness::append);
        harness.append("""

                    private static String normalize(Object value) {
                        if (value == null) return "null";
                        if (value.getClass().isArray()) {
                            StringBuilder result = new StringBuilder("[");
                            for (int i = 0; i < Array.getLength(value); i++) {
                                if (i > 0) result.append(", ");
                                result.append(normalizeNested(Array.get(value, i)));
                            }
                            return result.append("]").toString();
                        }
                        if (value instanceof Iterable<?> values) {
                            StringBuilder result = new StringBuilder("[");
                            boolean first = true;
                            for (Object item : values) {
                                if (!first) result.append(", ");
                                result.append(normalizeNested(item));
                                first = false;
                            }
                            return result.append("]").toString();
                        }
                        return String.valueOf(value);
                    }

                    private static String normalizeNested(Object value) {
                        return value instanceof String || value instanceof Character
                                ? quote(value.toString()) : normalize(value);
                    }

                    private static void printResult(String value) {
                        String encoded = java.util.Base64.getEncoder().encodeToString(
                                value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        System.out.print(encoded);
                    }

                    private static String quote(String value) {
                        StringBuilder result = new StringBuilder("\\\"");
                        for (int i = 0; i < value.length(); i++) {
                            char character = value.charAt(i);
                            switch (character) {
                                case '\\\\' -> result.append("\\\\\\\\");
                                case '"' -> result.append("\\\\\\\"");
                                case '\\n' -> result.append("\\\\n");
                                case '\\r' -> result.append("\\\\r");
                                case '\\t' -> result.append("\\\\t");
                                case '\\b' -> result.append("\\\\b");
                                case '\\f' -> result.append("\\\\f");
                                default -> {
                                    if (character < 0x20) {
                                        result.append(String.format("\\\\u%04x", (int) character));
                                    } else {
                                        result.append(character);
                                    }
                                }
                            }
                        }
                        return result.append("\\\"").toString();
                    }
                }
                """);
        return harness.toString();
    }

    public String encodeMethodInput(
            Question question,
            QuestionTestCase testCase,
            int testIndex
    ) throws IOException {
        List<String> parameterTypes = readParameterTypes(question);
        JsonNode arguments = objectMapper.readTree(testCase.getInputData());
        if (!arguments.isArray() || arguments.size() != parameterTypes.size()) {
            throw new IllegalArgumentException("Method input does not match its parameter metadata");
        }
        StringBuilder input = new StringBuilder().append(testIndex).append('\n');
        for (int index = 0; index < parameterTypes.size(); index++) {
            String type = parameterTypes.get(index);
            JsonNode argument = arguments.get(index);
            toJavaExpression(argument, type);
            appendArgument(input, argument, type);
        }
        return input.toString();
    }

    private String readExpression(String rawType, Map<String, String> readerMethods) {
        String type = normalizeType(rawType);
        if (type.endsWith("[]") || isCollectionType(type)) {
            String methodName = readerMethodName(type);
            if (!readerMethods.containsKey(type)) {
                readerMethods.put(type, buildReaderMethod(type, methodName, readerMethods));
            }
            return methodName + "(scanner)";
        }

        String simple = type.startsWith("java.lang.")
                ? type.substring("java.lang.".length()) : type;
        return switch (simple) {
            case "String" -> "readString(scanner)";
            case "boolean" -> "scanner.nextBoolean()";
            case "Boolean" -> "readBoolean(scanner)";
            case "char" -> "((char) scanner.nextInt())";
            case "Character" -> "readCharacter(scanner)";
            case "int" -> "scanner.nextInt()";
            case "Integer" -> "readInteger(scanner)";
            case "long" -> "scanner.nextLong()";
            case "Long" -> "readLong(scanner)";
            case "double" -> "scanner.nextDouble()";
            case "Double" -> "readDouble(scanner)";
            case "float" -> "scanner.nextFloat()";
            case "Float" -> "readFloat(scanner)";
            case "byte" -> "scanner.nextByte()";
            case "Byte" -> "readByte(scanner)";
            case "short" -> "scanner.nextShort()";
            case "Short" -> "readShort(scanner)";
            default -> throw new IllegalArgumentException("Unsupported Java input type: " + type);
        };
    }

    private String buildReaderMethod(
            String type,
            String methodName,
            Map<String, String> readerMethods
    ) {
        if (type.endsWith("[]")) {
            String componentType = type.substring(0, type.length() - 2);
            String componentRead = readExpression(componentType, readerMethods);
            String baseType = type.replace("[]", "");
            int dimensions = (type.length() - baseType.length()) / 2;
            String allocation = "new " + baseType + "[length]"
                    + "[]".repeat(dimensions - 1);
            return """
                    private static %s %s(Scanner scanner) {
                        int length = readLength(scanner);
                        if (length < 0) return null;
                        %s values = %s;
                        for (int i = 0; i < length; i++) {
                            values[i] = %s;
                        }
                        return values;
                    }

                    """.formatted(type, methodName, type, allocation, componentRead);
        }

        String elementType = genericElementType(type);
        String simpleCollection = type.substring(0, type.indexOf('<'));
        String canonicalCollection = switch (simpleCollection) {
            case "ArrayList", "java.util.ArrayList" -> "java.util.ArrayList";
            case "Collection", "java.util.Collection" -> "java.util.Collection";
            default -> "java.util.List";
        };
        String elementRead = readExpression(elementType, readerMethods);
        return """
                private static %s<%s> %s(Scanner scanner) {
                    int length = readLength(scanner);
                    if (length < 0) return null;
                    %s<%s> values = new %s<>();
                    for (int i = 0; i < length; i++) {
                        values.add(%s);
                    }
                    return values;
                }

                """.formatted(
                canonicalCollection,
                elementType,
                methodName,
                canonicalCollection,
                elementType,
                "java.util.ArrayList",
                elementRead
        );
    }

    private String readerMethodName(String type) {
        return "readValue_" + type.replaceAll("[^A-Za-z0-9]", "_")
                + "_" + Integer.toUnsignedString(type.hashCode(), 36);
    }

    private String methodReaderHelpers() {
        return """
                    private static int readLength(Scanner scanner) {
                        int length = scanner.nextInt();
                        if (length < -1) throw new IllegalArgumentException("Invalid array length");
                        return length;
                    }

                    private static String readString(Scanner scanner) {
                        String value = scanner.next();
                        if ("N".equals(value)) return null;
                        return new String(
                                java.util.Base64.getDecoder().decode(value.substring(1)),
                                java.nio.charset.StandardCharsets.UTF_8);
                    }

                    private static Boolean readBoolean(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Boolean.valueOf(value);
                    }

                    private static Character readCharacter(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : (char) Integer.parseInt(value);
                    }

                    private static Integer readInteger(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Integer.valueOf(value);
                    }

                    private static Long readLong(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Long.valueOf(value);
                    }

                    private static Double readDouble(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Double.valueOf(value);
                    }

                    private static Float readFloat(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Float.valueOf(value);
                    }

                    private static Byte readByte(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Byte.valueOf(value);
                    }

                    private static Short readShort(Scanner scanner) {
                        String value = scanner.next();
                        return "N".equals(value) ? null : Short.valueOf(value);
                    }

                """;
    }

    private void appendArgument(StringBuilder input, JsonNode value, String rawType)
            throws IOException {
        String type = normalizeType(rawType);
        if (type.endsWith("[]") || isCollectionType(type)) {
            if (value.isNull()) {
                input.append("-1\n");
                return;
            }
            input.append(value.size()).append('\n');
            String itemType = type.endsWith("[]")
                    ? type.substring(0, type.length() - 2)
                    : genericElementType(type);
            for (JsonNode item : value) {
                appendArgument(input, item, itemType);
            }
            return;
        }
        if (value.isNull()) {
            input.append("N\n");
            return;
        }
        if ("String".equals(type) || "java.lang.String".equals(type)) {
            input.append('s').append(java.util.Base64.getEncoder().encodeToString(
                    value.asText().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } else if ("char".equals(type) || "Character".equals(type)
                || "java.lang.Character".equals(type)) {
            input.append((int) value.asText().charAt(0));
        } else {
            input.append(value.asText());
        }
        input.append('\n');
    }

    public EvaluationResult evaluateMethod(
            Path workspace,
            List<QuestionTestCase> testCases,
            Question question
    ) throws IOException, InterruptedException {
        String returnType = normalizeType(question.getReturnType());
        List<TestCaseExecutionResult> results = new ArrayList<>();
        int passedTestCases = 0;
        long totalExecutionTimeMs = 0;
        boolean timedOut = false;
        boolean runtimeError = false;
        boolean outputLimitExceeded = false;

        for (int index = 0; index < testCases.size(); index++) {
            QuestionTestCase testCase = testCases.get(index);
            var execution = programRunner.execute(
                    workspace,
                    encodeMethodInput(question, testCase, index)
            );
            totalExecutionTimeMs += execution.executionTimeMs();
            String expected = normalizeExpected(testCase.getExpectedOutput(), returnType);
            String actual = decodeResult(execution.standardOutput());
            boolean passed = execution.exitCode() == 0
                    && !execution.timedOut()
                    && !execution.outputLimitExceeded()
                    && actual.equals(expected);
            if (passed) {
                passedTestCases++;
            }
            timedOut |= execution.timedOut();
            outputLimitExceeded |= execution.outputLimitExceeded();
            if (execution.exitCode() != 0
                    && !execution.timedOut()
                    && !execution.outputLimitExceeded()) {
                runtimeError = true;
            }
            if (testCase.getVisibility() == TestCaseVisibility.PUBLIC) {
                results.add(new TestCaseExecutionResult(
                        testCase.getSequenceOrder(),
                        testCase.getVisibility(),
                        passed,
                        testCase.getInputData(),
                        testCase.getExpectedOutput(),
                        execution.exitCode() == 0
                                ? actual : execution.standardError()
                ));
            }
            if (execution.timedOut() || execution.outputLimitExceeded()) {
                break;
            }
        }

        return new EvaluationResult(
                passedTestCases,
                testCases.size(),
                totalExecutionTimeMs,
                timedOut,
                runtimeError,
                outputLimitExceeded,
                results
        );
    }

    private List<String> readParameterTypes(Question question) throws IOException {
        String json = question.getParameterTypesJson();
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return objectMapper.readValue(json, new TypeReference<>() {});
    }

    private String normalizeExpected(String expectedOutput, String returnType)
            throws IOException {
        JsonNode expected = objectMapper.readTree(expectedOutput);
        if ("void".equals(returnType)) {
            if (!expected.isNull()
                    && !(expected.isTextual() && "null".equals(expected.asText()))) {
                throw new IllegalArgumentException("Void method test outputs must be null");
            }
            return "null";
        }
        toJavaExpression(expected, returnType);
        return canonical(expected);
    }

    private String canonical(JsonNode value) {
        if (value.isNull()) {
            return "null";
        }
        if (value.isArray()) {
            List<String> items = new ArrayList<>();
            value.forEach(item -> items.add(canonicalNested(item)));
            return "[" + String.join(", ", items) + "]";
        }
        if (value.isTextual()) {
            return value.asText();
        }
        return value.asText();
    }

    private String canonicalNested(JsonNode value) {
        if (value.isTextual()) {
            try {
                return objectMapper.writeValueAsString(value.asText());
            } catch (IOException exception) {
                throw new IllegalArgumentException("Unable to normalize string test output", exception);
            }
        }
        return canonical(value);
    }

    private String decodeResult(String output) {
        try {
            byte[] decoded = java.util.Base64.getDecoder().decode(normalize(output));
            return new String(decoded, java.nio.charset.StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            return "[Method output could not be decoded]";
        }
    }

    private String toJavaExpression(JsonNode value, String rawType) throws IOException {
        String type = normalizeType(rawType);
        if (!isSupportedType(type)) {
            throw new IllegalArgumentException("Unsupported Java parameter/return type: " + type);
        }
        if (type.endsWith("[]")) {
            if (!value.isArray()) {
                throw new IllegalArgumentException("Expected a JSON array for type " + type);
            }
            String componentType = type.substring(0, type.length() - 2);
            List<String> items = new ArrayList<>();
            for (JsonNode item : value) {
                items.add(toJavaExpression(item, componentType));
            }
            return "new " + componentType + "[]{" + String.join(", ", items) + "}";
        }
        if (isCollectionType(type)) {
            if (!value.isArray()) {
                throw new IllegalArgumentException("Expected a JSON array for type " + type);
            }
            String elementType = genericElementType(type);
            List<String> items = new ArrayList<>();
            for (JsonNode item : value) {
                items.add(toJavaExpression(item, elementType));
            }
            String array = "new " + elementType + "[]{" + String.join(", ", items) + "}";
            String list = "java.util.Arrays.asList(" + array + ")";
            if (type.startsWith("ArrayList") || type.startsWith("java.util.ArrayList")) {
                return "new java.util.ArrayList<>(" + list + ")";
            }
            return list;
        }
        if (value.isNull()) {
            if (isPrimitive(type)) {
                throw new IllegalArgumentException("Null is not valid for primitive type " + type);
            }
            return "null";
        }
        if ("String".equals(type) || "java.lang.String".equals(type)) {
            if (!value.isTextual()) {
                throw new IllegalArgumentException("Expected a string value");
            }
            return objectMapper.writeValueAsString(value.asText());
        }
        if ("boolean".equals(type) || "Boolean".equals(type)
                || "java.lang.Boolean".equals(type)) {
            if (!value.isBoolean()) {
                throw new IllegalArgumentException("Expected a boolean value");
            }
            return "boolean".equals(type) ? value.asText()
                    : "java.lang.Boolean.valueOf(" + value.asText() + ")";
        }
        if ("char".equals(type) || "Character".equals(type)
                || "java.lang.Character".equals(type)) {
            if (!value.isTextual() || value.asText().length() != 1) {
                throw new IllegalArgumentException("Expected a single-character string");
            }
            int character = value.asText().charAt(0);
            return "char".equals(type) ? "((char) " + character + ")"
                    : "java.lang.Character.valueOf((char) " + character + ")";
        }
        if (!value.isNumber()) {
            throw new IllegalArgumentException("Expected a numeric value for type " + type);
        }
        return numberExpression(value, type);
    }

    private String numberExpression(JsonNode value, String type) {
        String simple = type.startsWith("java.lang.")
                ? type.substring("java.lang.".length()) : type;
        return switch (simple) {
            case "int", "Integer" -> {
                if (!value.isIntegralNumber() || !value.canConvertToInt()) {
                    throw new IllegalArgumentException("Integer value is out of range");
                }
                String number = Integer.toString(value.intValue());
                yield "int".equals(simple) ? number
                        : "java.lang.Integer.valueOf(" + number + ")";
            }
            case "long", "Long" -> {
                if (!value.isIntegralNumber() || !value.canConvertToLong()) {
                    throw new IllegalArgumentException("Long value is out of range");
                }
                String number = value.longValue() + "L";
                yield "long".equals(simple) ? number
                        : "java.lang.Long.valueOf(" + number + ")";
            }
            case "byte", "Byte" -> {
                int number = value.intValue();
                if (!value.isIntegralNumber() || !value.canConvertToInt()
                        || number < Byte.MIN_VALUE || number > Byte.MAX_VALUE) {
                    throw new IllegalArgumentException("Byte value is out of range");
                }
                yield "byte".equals(simple) ? "((byte) " + number + ")"
                        : "java.lang.Byte.valueOf((byte) " + number + ")";
            }
            case "short", "Short" -> {
                int number = value.intValue();
                if (!value.isIntegralNumber() || !value.canConvertToInt()
                        || number < Short.MIN_VALUE || number > Short.MAX_VALUE) {
                    throw new IllegalArgumentException("Short value is out of range");
                }
                yield "short".equals(simple) ? "((short) " + number + ")"
                        : "java.lang.Short.valueOf((short) " + number + ")";
            }
            case "float", "Float" -> {
                float number = value.floatValue();
                if (!Float.isFinite(number)) {
                    throw new IllegalArgumentException("Float value is out of range");
                }
                String literal = Float.toString(number) + "f";
                yield "float".equals(simple) ? literal
                        : "java.lang.Float.valueOf(" + literal + ")";
            }
            case "double", "Double" -> {
                double number = value.doubleValue();
                if (!Double.isFinite(number)) {
                    throw new IllegalArgumentException("Double value is out of range");
                }
                String literal = Double.toString(number);
                yield "double".equals(simple) ? literal
                        : "java.lang.Double.valueOf(" + literal + ")";
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported numeric Java type: " + type);
        };
    }

    private boolean isSupportedType(String type) {
        if (type == null || type.isBlank()) {
            return false;
        }
        if ("void".equals(type)) {
            return true;
        }
        if (type.endsWith("[]")) {
            String componentType = type.substring(0, type.length() - 2);
            return !isCollectionType(componentType) && isSupportedType(componentType);
        }
        if (SIMPLE_TYPES.contains(type)) {
            return true;
        }
        if (isCollectionType(type)) {
            String elementType = genericElementType(type);
            return elementType != null && isSupportedType(elementType)
                    && !isPrimitive(elementType);
        }
        return false;
    }

    private boolean isCollectionType(String type) {
        int open = type.indexOf('<');
        int close = type.lastIndexOf('>');
        return open > 0 && close == type.length() - 1
                && COLLECTION_TYPES.contains(type.substring(0, open));
    }

    private String genericElementType(String type) {
        int open = type.indexOf('<');
        int close = type.lastIndexOf('>');
        if (open < 0 || close != type.length() - 1) {
            return null;
        }
        String elementType = type.substring(open + 1, close);
        return elementType.indexOf(',') >= 0 ? null : normalizeType(elementType);
    }

    private boolean isPrimitive(String type) {
        return Set.of(
                "int", "long", "double", "float", "boolean", "byte", "short", "char"
        ).contains(type);
    }

    private String normalizeType(String type) {
        return type == null ? "" : type.replaceAll("\\s+", "");
    }

    private String normalize(String output) {
        if (output == null) {
            return "";
        }
        return output.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    public record EvaluationResult(
            int passedTestCases,
            int totalTestCases,
            long executionTimeMs,
            boolean timedOut,
            boolean runtimeError,
            boolean outputLimitExceeded,
            List<TestCaseExecutionResult> testResults
    ) {}
}
