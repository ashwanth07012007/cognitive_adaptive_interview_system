
import Editor from "@monaco-editor/react";
import { Code2, Play } from "lucide-react";
import useBehaviorTracker from "../../hooks/useBehaviorTracker";

function CodeEditor({
    language,
    code,
    onCodeChange,
    sessionId,
    sessionQuestionId,
    onMetricsFlushed,
    onRunCode,
    executionLoading,
    executionResult,
    executionError,
    canExecute = true
}) {
    const {
        handleEditorMount,
        flushMetrics
    } = useBehaviorTracker(
        sessionId,
        sessionQuestionId,
        onMetricsFlushed
    );

    const publicResults = executionResult?.testResults?.filter(
        (result) => result.visibility === "PUBLIC"
    ) ?? [];
    const resultStatus = executionResult?.status?.toLowerCase() ?? "unknown";

    return (
        <section className="code-editor-panel">
            <div className="code-editor-header">
                <div className="editor-title">
                    <Code2 size={18} />
                    <h3>Code Editor</h3>
                </div>

                <div className="editor-actions">
                    <span className="editor-language">
                        {language.toUpperCase()}
                    </span>

                    <button
                        type="button"
                        className="run-code-button"
                        onClick={onRunCode}
                        disabled={
                            !canExecute ||
                            executionLoading ||
                            !sessionId ||
                            !sessionQuestionId
                        }
                    >
                        <Play size={15} />
                        {executionLoading ? "Running..." : "Run Code"}
                    </button>
                </div>
            </div>

            <div className="monaco-container">
                <Editor
                    height="100%"
                    language={language}
                    theme="vs-dark"
                    value={code}
                    onChange={(value) => onCodeChange(value ?? "")}
                    onMount={handleEditorMount}
                    options={{
                        fontSize: 14,
                        fontFamily: "Consolas, monospace",
                        minimap: { enabled: false },
                        automaticLayout: true,
                        scrollBeyondLastLine: false,
                        wordWrap: "on",
                        tabSize: 4,
                        insertSpaces: true,
                        lineNumbers: "on",
                        folding: true,
                        renderLineHighlight: "all",
                        suggestOnTriggerCharacters: true,
                        quickSuggestions: true,
                        padding: { top: 16 }
                    }}
                />
            </div>

            <div className="code-editor-footer">
                <span>Monaco Editor</span>
                <span>UTF-8</span>
            </div>

            {executionError && (
                <div className="execution-error">
                    {executionError}
                </div>
            )}

            {executionResult && (
                <div className={`execution-result-panel status-${resultStatus}`} role="status">
                    <div className="execution-result-header">
                        <strong className="execution-status-badge">
                            {executionResult.status.replaceAll("_", " ")}
                        </strong>

                        <span>
                            {executionResult.passedTestCases} /{" "}
                            {executionResult.totalTestCases} test cases passed
                        </span>
                    </div>

                    <p>
                        Execution time: {executionResult.executionTimeMs} ms
                    </p>

                    {executionResult.compilationError && (
                        <div className="execution-diagnostics">
                            <strong>Compiler output</strong>
                            <pre className="execution-output">
                                {executionResult.compilationError}
                            </pre>
                        </div>
                    )}

                    {publicResults.map((result) => (
                        <div
                            key={result.sequenceOrder}
                            className={`test-case-result ${result.passed ? "passed" : "failed"}`}
                        >
                            <strong className="test-case-result-status">
                                <span>Public test case {result.sequenceOrder}</span>
                                {result.passed ? "Passed" : "Failed"}
                            </strong>

                            <span className="test-case-output-label">Input</span>
                            <pre className="execution-output">{result.input}</pre>

                            <span className="test-case-output-label">Expected output</span>
                            <pre className="execution-output">{result.expectedOutput}</pre>

                            <span className="test-case-output-label">Actual output</span>
                            <pre className="execution-output">
                                {result.actualOutput === "" ? '""' : result.actualOutput}
                            </pre>
                        </div>
                    ))}
                </div>
            )}

            {!canExecute && (
                <p className="execution-info">
                    Java execution is currently available only for Java questions.
                </p>
            )}
        </section>
    );
}

export default CodeEditor;
