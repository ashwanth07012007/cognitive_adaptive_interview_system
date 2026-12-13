package com.cognitiveinterviewer.question.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    @Column(length = 30)
    private String expectedLanguage;

    @Column(columnDefinition = "TEXT")
    private String constraints;

    @Column(columnDefinition = "TEXT")
    private String examples;

    @Column(columnDefinition = "TEXT")
    private String starterCode;

    @Column(columnDefinition = "TEXT")
    private String sqlMetadata;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_type", nullable = false, length = 20)
    private ExecutionType executionType = ExecutionType.STDIN;

    @Column(name = "required_class_name", length = 100)
    private String requiredClassName = "Main";

    @Column(name = "method_name", length = 100)
    private String methodName;

    @Column(name = "parameter_types_json", columnDefinition = "TEXT")
    private String parameterTypesJson;

    @Column(name = "return_type", length = 200)
    private String returnType;

    private Integer timeLimitMinutes;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Question() {
    }

    // Getters and setters

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public String getExpectedLanguage() {
        return expectedLanguage;
    }

    public void setExpectedLanguage(String expectedLanguage) {
        this.expectedLanguage = expectedLanguage;
    }

    public String getConstraints() {
        return constraints;
    }

    public void setConstraints(String constraints) {
        this.constraints = constraints;
    }

    public String getExamples() {
        return examples;
    }

    public void setExamples(String examples) {
        this.examples = examples;
    }

    public String getStarterCode() { return starterCode; }
    public void setStarterCode(String starterCode) { this.starterCode = starterCode; }
    public String getSqlMetadata() { return sqlMetadata; }
    public void setSqlMetadata(String sqlMetadata) { this.sqlMetadata = sqlMetadata; }
    public ExecutionType getExecutionType() {
        return executionType == null ? ExecutionType.STDIN : executionType;
    }
    public void setExecutionType(ExecutionType executionType) { this.executionType = executionType; }
    public String getRequiredClassName() {
        if (requiredClassName == null || requiredClassName.isBlank()) {
            return getExecutionType() == ExecutionType.STDIN ? "Main" : null;
        }
        return requiredClassName;
    }
    public void setRequiredClassName(String requiredClassName) { this.requiredClassName = requiredClassName; }
    public String getMethodName() { return methodName; }
    public void setMethodName(String methodName) { this.methodName = methodName; }
    public String getParameterTypesJson() { return parameterTypesJson; }
    public void setParameterTypesJson(String parameterTypesJson) { this.parameterTypesJson = parameterTypesJson; }
    public String getReturnType() { return returnType; }
    public void setReturnType(String returnType) { this.returnType = returnType; }

    public Integer getTimeLimitMinutes() {
        return timeLimitMinutes;
    }

    public void setTimeLimitMinutes(Integer timeLimitMinutes) {
        this.timeLimitMinutes = timeLimitMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}