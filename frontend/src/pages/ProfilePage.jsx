import { useEffect, useState } from "react";
import { ArrowLeft, LogOut, UserRound } from "lucide-react";
import { useNavigate } from "react-router-dom";
import api from "../api/api";
import { useAuth } from "../auth/AuthContext";
import Sidebar from "../components/dashboard/Sidebar";
import "../styles/dashboard.css";
import "../styles/report.css";

export default function ProfilePage() {
    const navigate = useNavigate();
    const { logout } = useAuth();
    const [profile, setProfile] = useState(null);
    const [error, setError] = useState("");

    useEffect(() => {
        api.get("/account/me")
            .then((response) => setProfile(response.data))
            .catch((err) => setError(err.response?.data?.message || "Unable to load profile."));
    }, []);

    const signOut = () => {
        logout();
        navigate("/", { replace: true });
    };

    return (
        <div className="dashboard-layout">
            <Sidebar />
            <main className="dashboard-main">
                <div className="history-page">
                    <button className="report-back" onClick={() => navigate(-1)}><ArrowLeft size={16}/> Back</button>
                    <header className="history-header"><div><span>Account</span><h1>Profile & Settings</h1></div></header>
                    {error ? <div className="history-empty">{error}</div> : !profile ? <div className="history-loading">Loading account...</div> : (
                        <section className="report-panel profile-card">
                            <div className="profile-avatar"><UserRound size={24}/></div>
                            <div><span>Name</span><strong>{profile.name}</strong></div>
                            <div><span>Email</span><strong>{profile.email}</strong></div>
                            <div><span>Role</span><strong>{profile.role === "ADMIN" ? "Administrator" : "Candidate"}</strong></div>
                            <button className="danger-profile-button" onClick={signOut}><LogOut size={16}/> Sign out</button>
                        </section>
                    )}
                </div>
            </main>
        </div>
    );
}
