
import { useEffect, useState } from "react";
import api from "../../api/api";

function ProblemPanel({
    question,
    adaptiveMode = "TESTING",
    coachingHint,
    hintLoading,
    hintError,
    hintLimitReached,
    onRequestHint
}) {
    const [publicCases, setPublicCases] = useState([]);

    useEffect(() => {
        setPublicCases([]);
        if (!question?.questionId) return;
        api.get(`/questions/${question.questionId}/public-test-cases`)
            .then((response) => setPublicCases(response.data))
            .catch(() => setPublicCases([]));
    }, [question?.questionId]);

    if (!question) {
        return (
            <main className="workspace-problem">
                <h2>No question selected</h2>
                <p>Select a question from the navigation panel.</p>
            </main>
        );
    }

    return (
        <main className="workspace-problem">
            <div className="problem-heading">
                <div>
                    <span className="problem-category">
                        {question.category}
                    </span>
                    <h2>{question.title}</h2>
                </div>

                <span className={`difficulty-badge ${question.difficulty.toLowerCase()}`}>
                    {question.difficulty}
                </span>
            </div>
            <div className="problem-divider" />

            <section className="problem-description">
                <h3>Problem Statement</h3>
                <p>{question.description}</p>
            </section>
            {question.constraints && (
                <section className="problem-description">
                    <h3>Constraints</h3>
                    <p>{question.constraints}</p>
                </section>
            )}
            {question.examples && (
                <section className="problem-description">
                    <h3>Examples</h3>
                    <p>{question.examples}</p>
                </section>
            )}
            {publicCases.length > 0 && (
                <section className="problem-description">
                    <h3>Public test cases</h3>
                    <div className="public-test-cases">
                        {publicCases.map((testCase) => (
                            <div key={testCase.sequenceOrder}>
                                <strong>Case {testCase.sequenceOrder}</strong>
                                <pre>{testCase.inputData}</pre>
                                <span>Expected: {testCase.expectedOutput}</span>
                            </div>
                        ))}
                    </div>
                </section>
            )}

            <div className="problem-metadata">
                <span>Question {question.sequenceOrder}</span>
            </div>

            {adaptiveMode === "COACHING" && <section className="adaptive-coaching">
                <h3>Need a hint?</h3>
                <p className="coaching-description">
                    Ask for progressive guidance without revealing the full solution.
                </p>

                {coachingHint && (
                    <div className="coaching-hint" aria-live="polite">
                        <span className="hint-level">
                            HINT {coachingHint.hintLevel} OF 3
                        </span>
                        <p>{coachingHint.message}</p>
                    </div>
                )}

                {hintError && (
                    <p className="coaching-error" role="alert">
                        {hintError}
                    </p>
                )}

                <button
                    type="button"
                    className="coaching-hint-button"
                    onClick={onRequestHint}
                    disabled={hintLoading || hintLimitReached || coachingHint?.hintLevel >= 3}
                >
                    {hintLoading
                        ? "Generating hint..."
                        : hintLimitReached || coachingHint?.hintLevel >= 3
                            ? "Hint limit reached"
                            : hintError
                                ? "Retry hint"
                                : coachingHint
                                    ? "Get Next Hint"
                                    : "Get Hint"}
                </button>
            </section>}
        </main>
    );
}

export default ProblemPanel;
