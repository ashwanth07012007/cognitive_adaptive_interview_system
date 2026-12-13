
import { useAuth } from "../../auth/AuthContext";

export default function Topbar() {
    const { role } = useAuth();

    return (
        <header className="dashboard-topbar">

            <div>
                <h2>Dashboard</h2>
                <p>Welcome back. Ready to improve your skills?</p>
            </div>

            <div className="topbar-actions">
                <div className="user-avatar">
                    {role === "ADMIN" ? "A" : "C"}
                </div>
            </div>

        </header>
    );
}
