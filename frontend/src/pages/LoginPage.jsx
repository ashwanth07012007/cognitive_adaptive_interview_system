
import { useState } from "react";
import { ArrowLeft } from "lucide-react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import "./LoginPage.css";

export default function LoginPage() {

    const { login, register } = useAuth();
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const [mode, setMode] = useState(searchParams.get("mode") === "register" ? "register" : "login");
    const [fullName, setFullName] = useState("");

    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState("");
    const [loading, setLoading] = useState(false);

    const handleSubmit = async (event) => {
        event.preventDefault();

        setError("");
        setLoading(true);

        try {
            if (mode === "register") {
                await register({ fullName, email, password });
                await login({ email, password });
            } else {
                await login({ email, password });
            }
            navigate(
                localStorage.getItem("accessRole") === "ADMIN"
                    ? "/admin"
                    : "/dashboard",
                { replace: true }
            );

        } catch (err) {
            setError(
                err.response?.data?.message ||
                mode === "register"
                    ? "Registration failed. Please review your details."
                    : "Login failed. Check your email and password."
            );
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="login-container">
            <button className="auth-back" type="button" onClick={() => navigate("/")}>
                <ArrowLeft size={16} /> Back
            </button>
            <form className="login-card" onSubmit={handleSubmit}>
                <span className="auth-brand">Cognitive Interviewer</span>
                <h1>{mode === "register" ? "Create your account" : "Welcome back"}</h1>
                <p>{mode === "register" ? "Start your adaptive interview journey." : "Sign in to continue your interview preparation."}</p>

                {error && (
                    <div className="login-error">
                        {error}
                    </div>
                )}

                {mode === "register" && (
                    <>
                        <label>Full name</label>
                        <input
                            type="text"
                            value={fullName}
                            onChange={(e) => setFullName(e.target.value)}
                            placeholder="Enter your full name"
                            required
                        />
                    </>
                )}

                <label>Email</label>
                <input
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="Enter your email"
                    required
                />

                <label>Password</label>
                <input
                    type="password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Enter your password"
                    required
                />

                <button type="submit" disabled={loading}>
                    {loading
                        ? (mode === "register" ? "Creating account..." : "Signing in...")
                        : (mode === "register" ? "Create Account" : "Sign In")}
                </button>

                <button
                    type="button"
                    className="auth-switch"
                    onClick={() => setMode(mode === "login" ? "register" : "login")}
                >
                    {mode === "login"
                        ? "New candidate? Create an account"
                        : "Already registered? Sign in"}
                </button>

            </form>
        </div>
    );
}
