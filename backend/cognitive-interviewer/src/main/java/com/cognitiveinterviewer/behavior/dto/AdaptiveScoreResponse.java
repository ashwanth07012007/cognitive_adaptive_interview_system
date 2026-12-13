package com.cognitiveinterviewer.behavior.dto;

public record AdaptiveScoreResponse(
        Long sessionQuestionId,
        double pauseScore,
        double deletionScore,
        double editingScore,
        double hintScore,
        double totalScore,
        int struggleScore,
        String currentMode
) {}