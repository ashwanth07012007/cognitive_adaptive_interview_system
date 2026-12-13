import { useNavigate } from "react-router-dom";
import {
    Activity,
    ArrowRight,
    BrainCircuit,
    Code2,
    Gauge,
    ShieldCheck,
    Target
} from "lucide-react";
import "../styles/landing.css";

export default function LandingPage() {
    const navigate = useNavigate();

    return (
        <div className="landing-page">
            <header className="landing-nav">
                <button className="landing-brand" onClick={() => navigate("/")}>
                    <BrainCircuit size={22} />
                    Cognitive Interviewer
                </button>
                <div className="landing-nav-actions">
                    <button className="landing-login" onClick={() => navigate("/login")}>Login</button>
                    <button className="landing-register" onClick={() => navigate("/login?mode=register")}>
                        Get Started <ArrowRight size={16} />
                    </button>
                </div>
            </header>

            <main>
                <section className="landing-hero">
                    <div className="hero-copy">
                        <span className="hero-eyebrow"><Activity size={15} /> Adaptive technical assessment</span>
                        <h1>Measure how candidates <span>solve</span>, not just what they submit.</h1>
                        <p>
                            Cognitive-Load Adaptive Interviewer combines real Java execution with
                            behavioral signals to deliver a fair, evidence-based coding interview.
                        </p>
                        <div className="hero-actions">
                            <button className="hero-primary" onClick={() => navigate("/login?mode=register")}>
                                Start an Interview <ArrowRight size={17} />
                            </button>
                            <button className="hero-secondary" onClick={() => navigate("/login")}>Candidate Login</button>
                        </div>
                    </div>
                    <div className="hero-panel" aria-label="Adaptive interview process">
                        <div className="hero-panel-heading">
                            <span>Interview signal</span>
                            <strong>Adaptive</strong>
                        </div>
                        <div className="signal-grid">
                            <div><Gauge size={18} /><span>Hesitation</span><strong>Low</strong></div>
                            <div><Code2 size={18} /><span>Test pass</span><strong>82%</strong></div>
                            <div><Target size={18} /><span>Mode</span><strong>Reassessment</strong></div>
                        </div>
                        <div className="hero-chart">
                            {[38, 52, 46, 68, 58, 76, 82].map((height, index) => (
                                <span key={index} style={{ height: `${height}%` }} />
                            ))}
                        </div>
                    </div>
                </section>

                <section className="landing-section">
                    <div className="section-heading">
                        <span>Why it matters</span>
                        <h2>Traditional mocks miss the problem-solving process</h2>
                        <p>Final answers hide hesitation, repeated corrections, assistance needs, and recovery. We measure those signals alongside execution results.</p>
                    </div>
                    <div className="feature-grid">
                        <article><BrainCircuit size={22} /><h3>Behavioral tracking</h3><p>Pauses, deletions, editing patterns, active coding time, and hint usage are compared with a candidate's learned baseline.</p></article>
                        <article><Code2 size={22} /><h3>Real Java execution</h3><p>Candidate code compiles locally and runs against public and hidden test cases with timeout and output controls.</p></article>
                        <article><ShieldCheck size={22} /><h3>Adaptive guidance</h3><p>Coaching, recovery, reassessment, and testing modes change only when sustained signals justify a transition.</p></article>
                    </div>
                </section>

                <section className="landing-section workflow-section">
                    <div className="section-heading">
                        <span>Interview workflow</span>
                        <h2>From baseline to final report</h2>
                    </div>
                    <div className="workflow-grid">
                        <article><b>01</b><h3>Assess</h3><p>Start in normal testing mode and collect coding behavior.</p></article>
                        <article><b>02</b><h3>Adapt</h3><p>Receive progressive hints or guided recovery when struggle persists.</p></article>
                        <article><b>03</b><h3>Reassess</h3><p>Improve performance to earn reduced assistance and independent work.</p></article>
                        <article><b>04</b><h3>Report</h3><p>Review behavior, code correctness, attempts, hints, and strengths.</p></article>
                    </div>
                </section>
            </main>

            <footer className="landing-footer">
                <span>Cognitive Interviewer</span>
                <button onClick={() => navigate("/login?mode=register")}>Create an account <ArrowRight size={15} /></button>
            </footer>
        </div>
    );
}
