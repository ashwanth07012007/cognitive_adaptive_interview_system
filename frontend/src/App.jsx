
import {
    BrowserRouter,
    Routes,
    Route,
    Navigate
} from "react-router-dom";

import { AuthProvider } from "./auth/AuthContext";
import ProtectedRoute from "./auth/ProtectedRoute";
import InterviewWorkspace from "./pages/InterviewWorkspace";

import LoginPage from "./pages/LoginPage";
import Dashboard from "./pages/Dashboard";
import LandingPage from "./pages/LandingPage";
import InterviewHistory from "./pages/InterviewHistory";
import PerformanceReport from "./pages/PerformanceReport";
import AdminDashboard from "./pages/AdminDashboard";
import ProfilePage from "./pages/ProfilePage";

function App() {

    return (
        <AuthProvider>
            <BrowserRouter>

                <Routes>
                    <Route path="/" element={<LandingPage />} />

                    <Route
                        path="/login"
                        element={<LoginPage />}
                    />

                    <Route element={<ProtectedRoute />}>
                        <Route path="/dashboard" element={<Dashboard />} />
                        <Route path="/interview/:id" element={<InterviewWorkspace />} />
                        <Route path="/history" element={<InterviewHistory />} />
                        <Route path="/report/:id" element={<PerformanceReport />} />
                        <Route path="/performance" element={<InterviewHistory />} />
                        <Route path="/profile" element={<ProfilePage />} />
                        <Route
                            path="/admin"
                            element={<ProtectedRoute allowedRoles={["ADMIN"]} />}
                        >
                            <Route index element={<AdminDashboard />} />
                            <Route path="interviews" element={<AdminDashboard />} />
                            <Route path="candidates" element={<AdminDashboard />} />
                            <Route path="attendance" element={<AdminDashboard />} />
                            <Route path="reports" element={<AdminDashboard />} />
                        </Route>
                    </Route>

                    <Route
                        path="*"
                        element={<Navigate to="/dashboard" replace />}
                    />


                </Routes>

            </BrowserRouter>
        </AuthProvider>
    );
}

export default App;
