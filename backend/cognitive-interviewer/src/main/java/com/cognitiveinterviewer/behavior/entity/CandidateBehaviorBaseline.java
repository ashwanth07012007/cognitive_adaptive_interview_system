
package com.cognitiveinterviewer.behavior.entity;

import com.cognitiveinterviewer.question.entity.Category;
import com.cognitiveinterviewer.question.entity.Difficulty;
import com.cognitiveinterviewer.user.entity.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "candidate_behavior_baselines",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_candidate_category_difficulty",
                        columnNames = {"candidate_id", "category", "difficulty"}
                )
        }
)
public class CandidateBehaviorBaseline {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private User candidate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty;

    // Number of successful independent attempts used to learn this baseline
    @Column(nullable = false)
    private int sampleCount = 0;

    // Average pauses per active minute
    @Column(nullable = false)
    private double averagePauseRate = 0.0;

    // Average backspaces / total edits
    @Column(nullable = false)
    private double averageCorrectionRatio = 0.0;

    // Average edits per active minute
    @Column(nullable = false)
    private double averageEditsPerMinute = 0.0;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getCandidate() {
        return candidate;
    }

    public void setCandidate(User candidate) {
        this.candidate = candidate;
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

    public int getSampleCount() {
        return sampleCount;
    }

    public void setSampleCount(int sampleCount) {
        this.sampleCount = sampleCount;
    }

    public double getAveragePauseRate() {
        return averagePauseRate;
    }

    public void setAveragePauseRate(double averagePauseRate) {
        this.averagePauseRate = averagePauseRate;
    }

    public double getAverageCorrectionRatio() {
        return averageCorrectionRatio;
    }

    public void setAverageCorrectionRatio(double averageCorrectionRatio) {
        this.averageCorrectionRatio = averageCorrectionRatio;
    }

    public double getAverageEditsPerMinute() {
        return averageEditsPerMinute;
    }

    public void setAverageEditsPerMinute(double averageEditsPerMinute) {
        this.averageEditsPerMinute = averageEditsPerMinute;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
