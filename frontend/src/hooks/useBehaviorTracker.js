
import { useCallback, useEffect, useRef } from "react";
import api from "../api/api";

const PAUSE_THRESHOLD_MS = 15000;
const PAUSE_CHECK_INTERVAL_MS = 250;
const FLUSH_INTERVAL_MS = 10000;

export default function useBehaviorTracker(
    sessionId,
    sessionQuestionId,
    onMetricsFlushed
) {
    const editorRef = useRef(null);
    const editorListenersRef = useRef([]);

    const focusedRef = useRef(false);
    const focusStartedAtRef = useRef(null);

    const lastEditAtRef = useRef(null);
    const hasEditedRef = useRef(false);
    const pauseActiveRef = useRef(false);
    const lastMeaningfulActivityRef = useRef(performance.now());

    const metricsRef = useRef({
        activeTimeMs: 0,
        totalEditCount: 0,
        backspaceCount: 0,
        pauseCount: 0,
        longestPauseMs: 0,
        hintRequestCount: 0,
        inactivityMs: 0
    });

    // Track active editor time.
    const addActiveTime = useCallback(() => {
        if (focusStartedAtRef.current !== null) {
            const now = performance.now();

            const elapsed = now - focusStartedAtRef.current;

            metricsRef.current.activeTimeMs += Math.max(
                0,
                Math.round(elapsed)
            );

            focusStartedAtRef.current = now;
        }
    }, []);

    const startTrackingTime = useCallback(() => {
        if (
            focusedRef.current &&
            document.visibilityState === "visible" &&
            focusStartedAtRef.current === null
        ) {
            focusStartedAtRef.current = performance.now();
        }
    }, []);

    const recordMeaningfulActivity = useCallback(() => {
        lastMeaningfulActivityRef.current = performance.now();
        metricsRef.current.inactivityMs = 0;
    }, []);

    const stopTrackingTime = useCallback(() => {
        addActiveTime();
        focusStartedAtRef.current = null;
    }, [addActiveTime]);

    // Finish the current inactivity period.
    const finishInactivityPeriod = useCallback(() => {
        const lastEditAt = lastEditAtRef.current;

        if (lastEditAt === null) return;

        const pauseDuration = performance.now() - lastEditAt;

        if (pauseDuration >= PAUSE_THRESHOLD_MS) {

            // Count only if the timer hasn't counted this pause already.
            if (!pauseActiveRef.current) {
                metricsRef.current.pauseCount += 1;
            }

            metricsRef.current.longestPauseMs = Math.max(
                metricsRef.current.longestPauseMs,
                Math.round(pauseDuration)
            );
        }

        lastEditAtRef.current = null;
        pauseActiveRef.current = false;
    }, []);

    const handleEditorMount = useCallback((editor) => {
        editorRef.current = editor;

        const focusListener = editor.onDidFocusEditorText(() => {
            focusedRef.current = true;
            recordMeaningfulActivity();

            // Resume inactivity monitoring after editor focus returns.
            if (
                hasEditedRef.current &&
                lastEditAtRef.current === null
            ) {
                lastEditAtRef.current = performance.now();
            }

            startTrackingTime();
        });

        const blurListener = editor.onDidBlurEditorText(() => {
            finishInactivityPeriod();

            stopTrackingTime();
            focusedRef.current = false;
        });

        const changeListener = editor.onDidChangeModelContent((event) => {
            const now = performance.now();
            recordMeaningfulActivity();

            metricsRef.current.totalEditCount += 1;

            // Estimate deleted characters from Monaco content changes.
            for (const change of event.changes) {
                const deletedCharacters = Math.max(
                    0,
                    change.rangeLength - change.text.length
                );

                metricsRef.current.backspaceCount += deletedCharacters;
            }

            const lastEditAt = lastEditAtRef.current;

            if (lastEditAt !== null) {
                const pauseDuration = now - lastEditAt;

                if (pauseDuration >= PAUSE_THRESHOLD_MS) {

                    // Fallback in case the timer hasn't fired yet.
                    if (!pauseActiveRef.current) {
                        metricsRef.current.pauseCount += 1;
                    }

                    metricsRef.current.longestPauseMs = Math.max(
                        metricsRef.current.longestPauseMs,
                        Math.round(pauseDuration)
                    );
                }
            }

            // Reset inactivity monitoring after every edit.
            lastEditAtRef.current = now;
            pauseActiveRef.current = false;
            hasEditedRef.current = true;
        });

        editorListenersRef.current = [
            focusListener,
            blurListener,
            changeListener
        ];
    }, [
        startTrackingTime,
        stopTrackingTime,
        finishInactivityPeriod,
        recordMeaningfulActivity
    ]);

    const recordHintRequest = useCallback(() => {
        metricsRef.current.hintRequestCount += 1;
        recordMeaningfulActivity();
    }, [recordMeaningfulActivity]);

    // Persist cumulative metrics.
    const flushMetrics = useCallback(async () => {
        if (!sessionId || !sessionQuestionId) return;

        addActiveTime();

        const snapshot = { ...metricsRef.current };

        try {
            await api.post(
                `/interviews/${sessionId}/questions/${sessionQuestionId}/metrics`,
                snapshot
            );

            onMetricsFlushed?.();

        } catch (error) {
            console.error(
                "Failed to save behavior metrics:",
                error
            );
        }
    }, [
        sessionId,
        sessionQuestionId,
        addActiveTime,
        onMetricsFlushed
    ]);

    useEffect(() => {
        const handleMeaningfulActivity = () => {
            recordMeaningfulActivity();
        };
        window.addEventListener("interview:activity", handleMeaningfulActivity);

        const handleVisibilityChange = () => {
            if (document.visibilityState === "hidden") {
                finishInactivityPeriod();
                stopTrackingTime();
                flushMetrics();
            } else {
                if (
                    focusedRef.current &&
                    hasEditedRef.current &&
                    lastEditAtRef.current === null
                ) {
                    lastEditAtRef.current = performance.now();
                }

                startTrackingTime();
            }
        };

        document.addEventListener(
            "visibilitychange",
            handleVisibilityChange
        );

        // Check inactivity periodically, independently of typing events.
        const pauseCheckInterval = setInterval(() => {
            if (
                !focusedRef.current ||
                document.visibilityState !== "visible" ||
                lastEditAtRef.current === null ||
                pauseActiveRef.current
            ) {
                return;
            }

            const inactivityDuration =
                performance.now() - lastEditAtRef.current;

            if (inactivityDuration >= PAUSE_THRESHOLD_MS) {
                metricsRef.current.pauseCount += 1;
                pauseActiveRef.current = true;
            }
        }, PAUSE_CHECK_INTERVAL_MS);

        const metricsInterval = setInterval(() => {
            flushMetrics();
        }, FLUSH_INTERVAL_MS);

        const inactivityInterval = setInterval(() => {
            if (document.visibilityState !== "visible") return;
            const inactivityDuration =
                performance.now() - lastMeaningfulActivityRef.current;
            metricsRef.current.inactivityMs = Math.round(inactivityDuration);
            if (inactivityDuration >= 60000) {
                flushMetrics();
            }
        }, 1000);

        return () => {
            clearInterval(pauseCheckInterval);
            clearInterval(metricsInterval);
            clearInterval(inactivityInterval);
            window.removeEventListener("interview:activity", handleMeaningfulActivity);

            document.removeEventListener(
                "visibilitychange",
                handleVisibilityChange
            );

            finishInactivityPeriod();
            stopTrackingTime();
            flushMetrics();

            editorListenersRef.current.forEach((listener) => {
                listener.dispose();
            });

            editorListenersRef.current = [];
            editorRef.current = null;
        };
    }, [
        flushMetrics,
        startTrackingTime,
        stopTrackingTime,
        finishInactivityPeriod,
        recordMeaningfulActivity
    ]);

    return {
        handleEditorMount,
        recordHintRequest,
        flushMetrics
    };
}
