package com.cognitiveinterviewer.admin;

import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.question.entity.ExecutionType;
import com.cognitiveinterviewer.question.entity.Question;
import com.cognitiveinterviewer.question.repository.QuestionRepository;
import com.cognitiveinterviewer.execution.runner.JavaTestCaseEvaluator;
import com.cognitiveinterviewer.testcase.entity.QuestionTestCase;
import com.cognitiveinterviewer.testcase.entity.TestCaseVisibility;
import com.cognitiveinterviewer.testcase.repository.QuestionTestCaseRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class OllamaQuestionGenerator {

    private static final Logger log = LoggerFactory.getLogger(OllamaQuestionGenerator.class);
    private static final Pattern JAVA_CLASS_DECLARATION =
            Pattern.compile("\\bclass\\s+([A-Za-z_$][A-Za-z0-9_$]*)");
    private static final Pattern JAVA_METHOD_DECLARATION = Pattern.compile(
            "(?m)(?:(?:public|protected|private|static|final|synchronized|native|strictfp|abstract)\\s+)*"
                    + "([\\w.$<>?,\\[\\]]+)\\s+([A-Za-z_$][A-Za-z0-9_$]*)"
                    + "\\s*\\(([^)]*)\\)\\s*(?:throws\\s+[^\\{]+)?\\{"
    );
    private final ObjectMapper objectMapper;
    private final QuestionRepository questionRepository;
    private final QuestionTestCaseRepository testCaseRepository;
    private final JavaTestCaseEvaluator testCaseEvaluator;

    @Value("${ollama.url:http://localhost:11434}")
    private String ollamaUrl;

    @Value("${ollama.model:qwen2.5:3b}")
    private String ollamaModel;

    public OllamaQuestionGenerator(
            ObjectMapper objectMapper,
            QuestionRepository questionRepository,
            QuestionTestCaseRepository testCaseRepository,
            JavaTestCaseEvaluator testCaseEvaluator
    ) {
        this.objectMapper = objectMapper;
        this.questionRepository = questionRepository;
        this.testCaseRepository = testCaseRepository;
        this.testCaseEvaluator = testCaseEvaluator;
    }

    private void normalizeScalarMethodOutputs(JsonNode cases, String returnType) {
        if ("void".equals(returnType)
                || returnType.contains("<")
                || returnType.endsWith("[]")) {
            return;
        }
        for (JsonNode testCase : cases) {
            if (!(testCase instanceof ObjectNode objectCase)) {
                continue;
            }
            String output = testCaseValue(testCase, "expectedOutput");
            try {
                JsonNode parsed = objectMapper.readTree(output);
                if (!parsed.isArray() || parsed.size() != 1
                        || !parsed.get(0).isTextual()) {
                    continue;
                }
                String scalarText = parsed.get(0).asText();
                JsonNode normalized = isStringType(returnType)
                        || isCharacterType(returnType)
                        ? objectMapper.getNodeFactory().textNode(scalarText)
                        : objectMapper.readTree(scalarText);
                objectCase.put("expectedOutput", normalized.toString());
            } catch (java.io.IOException | RuntimeException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Generated method test case has an invalid expected output");
            }
        }
    }

    private boolean isStringType(String type) {
        return "String".equals(type) || "java.lang.String".equals(type);
    }

    private boolean isCharacterType(String type) {
        return "char".equals(type) || "Character".equals(type)
                || "java.lang.Character".equals(type);
    }

    private MethodMetadata normalizeMethodMetadata(
            String requiredClassName,
            String methodName,
            String returnType,
            JsonNode parameterTypes,
            String starterCode
    ) {
        Matcher classMatcher = JAVA_CLASS_DECLARATION.matcher(starterCode);
        List<String> declaredClasses = new ArrayList<>();
        while (classMatcher.find()) {
            declaredClasses.add(classMatcher.group(1));
        }

        String targetClass = requiredClassName != null
                && requiredClassName.matches("[A-Za-z_$][A-Za-z0-9_$]*")
                && !"Main".equals(requiredClassName)
                ? requiredClassName
                : "Solution";
        if (!declaredClasses.contains(targetClass)) {
            List<String> candidateClasses = declaredClasses.stream()
                    .filter(name -> !"Main".equals(name))
                    .toList();
            if (candidateClasses.size() == 1) {
                targetClass = candidateClasses.get(0);
            } else if (declaredClasses.size() == 1) {
                String declaredClass = declaredClasses.get(0);
                starterCode = starterCode.replaceFirst(
                        "\\bclass\\s+" + Pattern.quote(declaredClass) + "\\b",
                        "class " + targetClass
                );
            }
        }
        if (declaredClasses.size() == 1
                && !declaredClasses.get(0).equals(targetClass)) {
            String declaredClass = declaredClasses.get(0);
            starterCode = starterCode.replaceFirst(
                    "\\bclass\\s+" + Pattern.quote(declaredClass) + "\\b",
                    "class " + targetClass
            );
        }
        requiredClassName = targetClass;

        List<MethodDeclaration> methods = findMethodDeclarations(starterCode);
        String requestedMethodName = methodName;
        MethodDeclaration selected = methods.stream()
                .filter(method -> method.name().equals(requestedMethodName))
                .findFirst()
                .orElse(null);
        if (selected == null) {
            List<MethodDeclaration> candidates = methods.stream()
                    .filter(method -> !"main".equals(method.name()))
                    .toList();
            if (candidates.size() == 1) {
                selected = candidates.get(0);
            }
        }
        if (selected != null) {
            methodName = selected.name();
            returnType = selected.returnType();
            parameterTypes = objectMapper.valueToTree(selected.parameterTypes());
        }

        return new MethodMetadata(
                requiredClassName,
                methodName,
                returnType,
                parameterTypes,
                starterCode,
                selected == null ? List.of() : selected.parameterNames()
        );
    }

    private List<MethodDeclaration> findMethodDeclarations(String source) {
        Matcher matcher = JAVA_METHOD_DECLARATION.matcher(source);
        List<MethodDeclaration> declarations = new ArrayList<>();
        while (matcher.find()) {
            String returnType = matcher.group(1).replaceAll("\\s+", "");
            String methodName = matcher.group(2);
            List<String> parameterTypes = new ArrayList<>();
            List<String> parameterNames = new ArrayList<>();
            String parameters = matcher.group(3).trim();
            boolean valid = true;
            if (!parameters.isEmpty()) {
                for (String parameter : parameters.split(",")) {
                    String[] tokens = parameter.trim().split("\\s+");
                    List<String> typeTokens = new ArrayList<>();
                    for (int index = 0; index < tokens.length - 1; index++) {
                        if (!"final".equals(tokens[index])) {
                            typeTokens.add(tokens[index]);
                        }
                    }
                    if (typeTokens.isEmpty() || tokens.length < 2) {
                        valid = false;
                        break;
                    }
                    parameterTypes.add(String.join("", typeTokens));
                    parameterNames.add(tokens[tokens.length - 1]);
                }
            }
            if (valid) {
                declarations.add(new MethodDeclaration(
                        returnType,
                        methodName,
                        parameterTypes,
                        parameterNames
                ));
            }
        }
        return declarations;
    }

    private record MethodDeclaration(
            String returnType,
            String name,
            List<String> parameterTypes,
            List<String> parameterNames
    ) {
    }

    private record MethodMetadata(
            String requiredClassName,
            String methodName,
            String returnType,
            JsonNode parameterTypes,
            String starterCode,
            List<String> parameterNames
    ) {
    }

    private String resolveInstalledModel() throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(ollamaUrl + "/api/tags"))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .build();
        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Ollama is unavailable");
        }

        JsonNode models = objectMapper.readTree(response.body()).path("models");
        if (models.isArray()) {
            for (JsonNode model : models) {
                String name = text(model, "name");
                if (name.equals(ollamaModel)) {
                    return name;
                }
            }
            for (JsonNode model : models) {
                String name = text(model, "name");
                if (name.startsWith("qwen")) {
                    return name;
                }
            }
            for (JsonNode model : models) {
                String name = text(model, "name");
                if (!name.contains("embed")) {
                    return name;
                }
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "No Ollama text-generation model is installed");
    }

    @Transactional
    public Question generate(Category category, Difficulty difficulty, int timeLimitMinutes) {
        if (category == Category.SQL) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "SQL question generation is not implemented. Generate a DSA question."
            );
        }
        String prompt = buildPrompt(category, difficulty, timeLimitMinutes);

        ResponseStatusException lastValidationFailure = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                String attemptPrompt = attempt == 0
                        ? prompt
                        : prompt + "\nYour previous response was invalid. Return executionType STDIN, "
                        + "requiredClassName Main, and starterCode for a complete public class Main "
                        + "whose main method reads every input with java.util.Scanner from System.in. "
                        + "Test case input must be raw stdin text and expectedOutput must be exact stdout. "
                        + "Return a complete corrected JSON object.";
                String generatedJson =
                        generateFromOllama(attemptPrompt, Duration.ofSeconds(120), true);
                JsonNode generated = objectMapper.readTree(generatedJson);
                Question question = validateAndSave(
                        generated,
                        category,
                        difficulty,
                        timeLimitMinutes
                );
                if (question.getExecutionType() != ExecutionType.STDIN
                        || !isCompleteStdinProgram(question.getStarterCode())) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            "Generated DSA question must use a Main class that reads input with Scanner"
                    );
                }
                return question;
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode() != HttpStatus.BAD_GATEWAY
                        || attempt == 1) {
                    throw exception;
                }
                lastValidationFailure = exception;
                log.warn("Ollama generated an invalid question; requesting one corrected response: {}",
                        exception.getReason());
            } catch (java.io.IOException | IllegalArgumentException exception) {
                if (attempt == 1) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            "Ollama response was invalid or could not be validated");
                }
                log.warn("Ollama returned invalid question JSON; requesting one corrected response");
            }
        }
        throw lastValidationFailure == null
                ? new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Ollama could not generate a valid question")
                : lastValidationFailure;
    }

    public String generateText(String prompt) {
        return generateFromOllama(prompt, Duration.ofSeconds(90), false);
    }

    private String generateFromOllama(String prompt, Duration timeout, boolean jsonFormat) {
        try {
            java.util.Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("model", resolveInstalledModel());
            payload.put("prompt", prompt);
            payload.put("stream", false);
            if (jsonFormat) {
                payload.put("format", "json");
            }
            String requestBody = objectMapper.writeValueAsString(payload);
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create(ollamaUrl + "/api/generate"))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();
            HttpResponse<String> response = null;
            for (int attempt = 0; attempt < 2; attempt++) {
                response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() < 500 || attempt == 1) {
                    break;
                }
                log.warn(
                        "Ollama generation returned HTTP {} (attempt {}): {}",
                        response.statusCode(),
                        attempt + 1,
                        errorDetail(response.body())
                );
                Thread.sleep(500);
            }

            if (response == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Ollama did not return a generation response");
            }
            if (response.statusCode() == 404) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "The configured Ollama model '" + ollamaModel
                                + "' is not installed. Install it or set OLLAMA_MODEL.");
            }
            if (response.statusCode() != 200) {
                String detail = errorDetail(response.body());
                log.error(
                        "Ollama generation failed with HTTP {}: {}",
                        response.statusCode(),
                        detail
                );
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Ollama returned HTTP " + response.statusCode()
                                + (detail.isBlank() ? "" : ": " + detail));
            }

            String result = objectMapper.readTree(response.body())
                    .path("response")
                    .asText("")
                    .trim();
            if (result.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Ollama returned an empty response");
            }
            return result;
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (java.net.http.HttpTimeoutException exception) {
            throw new ResponseStatusException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Ollama did not respond before the generation timeout.");
        } catch (java.net.ConnectException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Ollama is unavailable. Start Ollama and try again.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Ollama generation was interrupted.");
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Ollama returned an invalid response.");
        }
    }

    private String errorDetail(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "";
        }
        try {
            String detail = objectMapper.readTree(responseBody)
                    .path("error")
                    .asText(responseBody);
            detail = detail.replaceAll("[\\r\\n\\t]+", " ").trim();
            return detail.length() > 300 ? detail.substring(0, 300) : detail;
        } catch (java.io.IOException exception) {
            String detail = responseBody.replaceAll("[\\r\\n\\t]+", " ").trim();
            return detail.length() > 300 ? detail.substring(0, 300) : detail;
        }
    }

    Question validateAndSave(
            JsonNode generated,
            Category category,
            Difficulty difficulty,
            int timeLimitMinutes
    ) {
        String title = text(generated, "title");
        String description = text(generated, "description");
        String constraints = text(generated, "constraints");
        String examples = text(generated, "examples");
        String starterCode = text(generated, "starterCode");
        if (category == Category.DSA) {
            starterCode = completeStdinStarter(starterCode);
        }
        String sqlMetadata = text(generated, "sqlMetadata");
        ExecutionType executionType = parseExecutionType(generated, category, starterCode);
        String requiredClassName = text(generated, "requiredClassName");
        String methodName = text(generated, "methodName");
        String returnType = text(generated, "returnType");
        JsonNode parameterTypes = generated.path("parameterTypes");
        List<String> parameterNames = List.of();
        if (executionType == ExecutionType.STDIN) {
            requiredClassName = "Main";
            methodName = "";
            returnType = "";
            parameterTypes = objectMapper.createArrayNode();
        } else if (executionType == ExecutionType.METHOD) {
            MethodMetadata metadata = normalizeMethodMetadata(
                    requiredClassName,
                    methodName,
                    returnType,
                    parameterTypes,
                    starterCode
            );
            requiredClassName = metadata.requiredClassName();
            methodName = metadata.methodName();
            returnType = metadata.returnType();
            parameterTypes = metadata.parameterTypes();
            starterCode = metadata.starterCode();
            parameterNames = metadata.parameterNames();
        }

        if (title.length() < 5 || description.length() < 30
                || constraints.isBlank() || examples.isBlank()
                || (category == Category.DSA && starterCode.isBlank())
                || (category == Category.SQL && sqlMetadata.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Generated question is incomplete");
        }
        if (category == Category.DSA) {
            validateJavaMetadata(
                    executionType,
                    requiredClassName,
                    methodName,
                    returnType,
                    parameterTypes,
                    starterCode
            );
        }

        boolean duplicateTitle = questionRepository.findByActiveTrue().stream()
                .anyMatch(question -> question.getTitle()
                        .equalsIgnoreCase(title.trim()));
        if (duplicateTitle) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A similar question already exists");
        }

        JsonNode publicCases = generated.path("publicTestCases");
        JsonNode hiddenCases = generated.path("hiddenTestCases");
        if (!publicCases.isArray() || !hiddenCases.isArray()
                || publicCases.size() == 0 || hiddenCases.size() == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Generated question must include public and hidden test cases");
        }
        if (executionType == ExecutionType.METHOD) {
            normalizeMethodInputs(publicCases, parameterTypes, parameterNames);
            normalizeMethodInputs(hiddenCases, parameterTypes, parameterNames);
            normalizeScalarMethodOutputs(publicCases, returnType);
            normalizeScalarMethodOutputs(hiddenCases, returnType);
        }
        validateTestCases(publicCases);
        validateTestCases(hiddenCases);

        Question question = new Question();
        question.setTitle(title.trim());
        question.setDescription(description);
        question.setCategory(category);
        question.setDifficulty(difficulty);
        question.setExpectedLanguage(category == Category.DSA ? "Java" : "SQL");
        question.setConstraints(constraints);
        question.setExamples(examples);
        question.setStarterCode(starterCode);
        question.setSqlMetadata(sqlMetadata);
        question.setExecutionType(executionType);
        question.setRequiredClassName(requiredClassName.isBlank() ? null : requiredClassName);
        question.setMethodName(methodName.isBlank() ? null : methodName);
        question.setParameterTypesJson(parameterTypes.isArray()
                ? parameterTypes.toString() : "[]");
        question.setReturnType(returnType.isBlank() ? null : returnType);
        question.setTimeLimitMinutes(timeLimitMinutes);

        if (executionType == ExecutionType.METHOD) {
            List<QuestionTestCase> validationCases = new java.util.ArrayList<>();
            addValidationCases(validationCases, question, publicCases);
            addValidationCases(validationCases, question, hiddenCases);
            try {
                testCaseEvaluator.buildMethodHarness(question, validationCases);
            } catch (Exception exception) {
                log.warn(
                        "Generated METHOD question failed harness validation: {}: {}",
                        exception.getClass().getSimpleName(),
                        exception.getMessage()
                );
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Generated method signature or structured test cases are invalid");
            }
        }

        question = questionRepository.save(question);

        saveTestCases(question, publicCases, TestCaseVisibility.PUBLIC, 1);
        saveTestCases(
                question,
                hiddenCases,
                TestCaseVisibility.HIDDEN,
                publicCases.size() + 1
        );
        return question;
    }

    private void addValidationCases(
            java.util.List<QuestionTestCase> destination,
            Question question,
            JsonNode cases
    ) {
        int sequence = destination.size() + 1;
        for (JsonNode testCase : cases) {
            QuestionTestCase entity = new QuestionTestCase();
            entity.setQuestion(question);
            entity.setInputData(testCaseValue(testCase, "input"));
            entity.setExpectedOutput(testCaseValue(testCase, "expectedOutput"));
            entity.setVisibility(TestCaseVisibility.PUBLIC);
            entity.setSequenceOrder(sequence++);
            destination.add(entity);
        }
    }

    private String testCaseValue(JsonNode testCase, String field) {
        JsonNode value = testCase.get(field);
        if (value == null || value.isNull()) {
            return "";
        }
        if (value.isTextual()) {
            return value.asText().trim();
        }
        return value.toString();
    }

    private void normalizeMethodInputs(
            JsonNode cases,
            JsonNode parameterTypes,
            List<String> parameterNames
    ) {
        if (!(parameterTypes instanceof com.fasterxml.jackson.databind.node.ArrayNode types)) {
            return;
        }
        int testCaseIndex = 0;
        for (JsonNode testCase : cases) {
            testCaseIndex++;
            if (!(testCase instanceof ObjectNode objectCase)) {
                continue;
            }
            String input = testCaseValue(testCase, "input");
            try {
                JsonNode arguments = objectMapper.readTree(input);
                if (arguments.isObject() && parameterNames.size() == types.size()) {
                    var orderedArguments = objectMapper.createArrayNode();
                    boolean allPresent = true;
                    for (String parameterName : parameterNames) {
                        JsonNode value = arguments.get(parameterName);
                        if (value == null) {
                            allPresent = false;
                            break;
                        }
                        orderedArguments.add(value);
                    }
                    if (allPresent) {
                        arguments = orderedArguments;
                    } else if (arguments.path("args").isArray()) {
                        arguments = arguments.path("args");
                    }
                }
                if (types.size() == 1 && isAggregateType(types.get(0).asText())) {
                    boolean alreadyWrapped = arguments.isArray()
                            && arguments.size() == 1
                            && arguments.get(0).isArray();
                    if (!alreadyWrapped) {
                        arguments = objectMapper.createArrayNode().add(arguments);
                    }
                }
                if (!arguments.isArray() && types.size() == 1) {
                    arguments = objectMapper.createArrayNode().add(arguments);
                }
                if (!arguments.isArray() || arguments.size() != types.size()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_GATEWAY,
                            "Generated method test case " + testCaseIndex
                                    + " has " + (arguments.isArray() ? arguments.size() : 0)
                                    + " arguments, but its signature requires " + types.size());
                }
                objectCase.put("input", objectMapper.writeValueAsString(arguments));
            } catch (java.io.IOException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Generated method test input is not valid JSON");
            }
        }
    }

    private boolean isAggregateType(String type) {
        String normalized = type.replaceAll("\\s+", "");
        return normalized.endsWith("[]") || normalized.contains("<");
    }

    private String completeStdinStarter(String starterCode) {
        if (!looksLikeStdinProgram(starterCode)) {
            return starterCode;
        }
        String code = starterCode;
        if (!code.contains("import java.util.Scanner")
                && !code.contains("java.util.*")) {
            code = "import java.util.Scanner;\n" + code;
        }
        if (!code.matches("(?s).*\\bclass\\s+Main\\b.*")) {
            Matcher classMatcher = JAVA_CLASS_DECLARATION.matcher(code);
            if (classMatcher.find()) {
                String declaredClass = classMatcher.group(1);
                code = code.replaceFirst(
                        "\\bclass\\s+" + Pattern.quote(declaredClass) + "\\b",
                        "class Main"
                );
            }
        }
        if (!code.contains("new Scanner")) {
            code = code.replaceFirst(
                    "(static\\s+void\\s+main\\s*\\([^)]*\\)\\s*\\{)",
                    "$1\n        Scanner sc = new Scanner(System.in);"
            );
        }
        return code;
    }

    private boolean looksLikeStdinProgram(String starterCode) {
        return starterCode.contains("static void main")
                && (starterCode.contains("Scanner")
                || starterCode.matches("(?s).*\\bclass\\s+Main\\b.*"));
    }

    private boolean isCompleteStdinProgram(String starterCode) {
        return starterCode != null
                && starterCode.matches("(?s).*\\bclass\\s+Main\\b.*")
                && starterCode.contains("static void main")
                && starterCode.contains("Scanner")
                && starterCode.contains("System.in");
    }

    private ExecutionType parseExecutionType(
            JsonNode generated,
            Category category,
            String starterCode
    ) {
        String value = text(generated, "executionType").toUpperCase(Locale.ROOT);
        if (category == Category.SQL && "SQL".equals(value)) {
            return ExecutionType.SQL;
        }
        if (category == Category.DSA && isCompleteStdinProgram(starterCode)) {
            return ExecutionType.STDIN;
        }
        if (category == Category.DSA
                && ("STDIN".equals(value) || "METHOD".equals(value))) {
            return ExecutionType.valueOf(value);
        }
        if (category == Category.DSA) {
            boolean declaresClass = JAVA_CLASS_DECLARATION.matcher(starterCode).find();
            boolean declaresMethod = findMethodDeclarations(starterCode).stream()
                    .anyMatch(method -> !"main".equals(method.name()));
            if (declaresClass && declaresMethod) {
                log.warn("Ollama returned unsupported executionType '{}'; inferred METHOD from starter code",
                        value);
                return ExecutionType.METHOD;
            }
        }
        throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Generated question has an invalid execution type");
    }

    private void validateJavaMetadata(
            ExecutionType executionType,
            String className,
            String methodName,
            String returnType,
            JsonNode parameterTypes,
            String starterCode
    ) {
        if (!parameterTypes.isArray()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Generated question is missing Java parameter metadata");
        }
        if (executionType == ExecutionType.STDIN) {
            if (!"Main".equals(className) || !isCompleteStdinProgram(starterCode)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Generated stdin question must include a complete Main class that reads input with Scanner");
            }
            return;
        }
        if (executionType != ExecutionType.METHOD
                || className.isBlank()
                || !className.matches("[A-Za-z_$][A-Za-z0-9_$]*")
                || "Main".equals(className)
                || methodName.isBlank()
                || !methodName.matches("[A-Za-z_$][A-Za-z0-9_$]*")
                || !starterCode.matches("(?s).*\\bclass\\s+"
                + java.util.regex.Pattern.quote(className) + "\\b.*")
                || !starterCode.matches("(?s).*\\b"
                + java.util.regex.Pattern.quote(methodName) + "\\s*\\(.*")
                || returnType.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Generated method question has inconsistent class or method metadata");
        }
        List<String> parameterTypeNames = new java.util.ArrayList<>();
        for (JsonNode parameterType : parameterTypes) {
            if (!parameterType.isTextual() || parameterType.asText().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Generated method question has invalid parameter types");
            }
            parameterTypeNames.add(parameterType.asText().replaceAll("\\s+", ""));
        }
        MethodDeclaration signature = findMethodDeclarations(starterCode).stream()
                .filter(method -> method.name().equals(methodName))
                .findFirst()
                .orElse(null);
        if (signature == null || !signature.returnType().equals(returnType.replaceAll("\\s+", ""))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Generated starter code does not declare the configured method signature");
        }
        List<String> declaredTypes = signature.parameterTypes();
        if (!parameterTypeNames.equals(declaredTypes)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Generated method parameter metadata does not match its starter code");
        }
    }

    private void validateTestCases(JsonNode cases) {
        for (JsonNode testCase : cases) {
            String input = testCaseValue(testCase, "input");
            String output = testCaseValue(testCase, "expectedOutput");
            if (input.isBlank() || output.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "A generated test case has missing input or output");
            }
        }
    }

    private void saveTestCases(
            Question question,
            JsonNode cases,
            TestCaseVisibility visibility,
            int startSequence
    ) {
        int start = startSequence;
        for (JsonNode testCase : cases) {
            String input = testCaseValue(testCase, "input");
            String output = testCaseValue(testCase, "expectedOutput");
            if (input.isBlank() || output.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "A generated test case has missing input or output");
            }
            QuestionTestCase entity = new QuestionTestCase();
            entity.setQuestion(question);
            entity.setInputData(input);
            entity.setExpectedOutput(output);
            entity.setVisibility(visibility);
            entity.setSequenceOrder(start++);
            testCaseRepository.save(entity);
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? "" : value.asText().trim();
    }

    private String buildPrompt(Category category, Difficulty difficulty, int timeLimitMinutes) {
        return """
                Generate ONE valid %s Java interview problem for %s difficulty.
                SQL is not supported. Do not generate a SQL problem.
                Return ONLY a JSON object with this exact structure:
                {
                  "title": "string",
                  "description": "string",
                  "constraints": "string",
                  "examples": "string",
                  "starterCode": "string",
                  "sqlMetadata": "",
                  "executionType": "STDIN",
                  "requiredClassName": "Main",
                  "methodName": null,
                  "parameterTypes": [],
                  "returnType": null,
                  "publicTestCases": [{"input":"string","expectedOutput":"string"}],
                  "hiddenTestCases": [{"input":"string","expectedOutput":"string"}]
                }
                executionType must be STDIN. starterCode must be a complete Java program for this exact problem:
                import java.util.Scanner, declare public class Main, and declare public static void main(String[] args).
                main must create Scanner sc = new Scanner(System.in) and read every input the problem describes.
                Leave the solution logic as a clear TODO inside Main. Do not use a package declaration.
                Do not use class Solution or a method-only starter.
                Each test case input is the raw stdin text the program reads. expectedOutput is the exact stdout text,
                including line breaks the program must print. Do not use JSON argument arrays.
                Include at least 2 public and 4 hidden test cases with correct expected outputs.
                The problem must be solvable within %d minutes, non-duplicative, and suitable for %s difficulty.
                """.formatted(
                        category.name(),
                        difficulty.name().toLowerCase(Locale.ROOT),
                        timeLimitMinutes,
                        difficulty.name().toLowerCase(Locale.ROOT)
                );
    }
}
