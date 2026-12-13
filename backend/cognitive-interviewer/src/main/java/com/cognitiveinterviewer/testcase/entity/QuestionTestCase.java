
package com.cognitiveinterviewer.testcase.entity;

import com.cognitiveinterviewer.question.entity.Question;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "question_test_cases",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_question_testcase_order",
                        columnNames = {"question_id", "sequence_order"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_testcase_question",
                        columnList = "question_id"
                )
        }
)
public class QuestionTestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "input_data", nullable = false,
            columnDefinition = "TEXT")
    private String inputData;

    @Column(name = "expected_output", nullable = false,
            columnDefinition = "TEXT")
    private String expectedOutput;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TestCaseVisibility visibility;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public QuestionTestCase() {
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public void setQuestion(Question question) {
        this.question = question;
    }

    public String getInputData() {
        return inputData;
    }

    public void setInputData(String inputData) {
        this.inputData = inputData;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public void setExpectedOutput(String expectedOutput) {
        this.expectedOutput = expectedOutput;
    }

    public TestCaseVisibility getVisibility() {
        return visibility;
    }

    public void setVisibility(TestCaseVisibility visibility) {
        this.visibility = visibility;
    }

    public Integer getSequenceOrder() {
        return sequenceOrder;
    }

    public void setSequenceOrder(Integer sequenceOrder) {
        this.sequenceOrder = sequenceOrder;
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
