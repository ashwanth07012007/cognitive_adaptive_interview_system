# 🧠 Cognitive-Load Adaptive Interviewer

### An AI-Powered Adaptive Coding Interview Platform

**Cognitive-Load Adaptive Interviewer** is an intelligent interview platform designed to evaluate not only how correctly a candidate solves coding problems, but also how they approach problem-solving.

Unlike traditional coding platforms that focus primarily on test-case results, this system observes candidate behavior during an interview, identifies potential cognitive difficulties, and dynamically adapts the interview experience.

Using behavioral analytics, adaptive scoring, locally executed Java programs, and Ollama-powered AI assistance, the platform aims to provide a more comprehensive understanding of a candidate's technical ability and problem-solving process.

---

## 🚀 Key Features

### 👨‍💼 Admin Management
- Create and schedule interview sessions.
- Configure interview duration, categories, and difficulty.
- Assign AI-generated questions to interview sessions.
- Monitor candidate participation.
- Review candidate interview performance and results.

### 👨‍💻 Candidate Interview Workspace
- View assigned interview sessions.
- Start and complete scheduled interviews.
- Solve DSA and SQL questions.
- Write code using the Monaco code editor.
- View public test cases and execution results.
- Request contextual AI-generated hints.
- Track interview time and remaining duration.

### 🤖 AI-Powered Question Generation
- Generate DSA and SQL interview questions using Ollama.
- Generate problem statements, constraints, examples, and test cases.
- Generate starter code based on the question structure.
- Generate contextual hints based on the current question.
- Reduce manually maintained question-bank requirements.

### 🧠 Cognitive-Load Monitoring
The platform monitors candidate coding behavior, including:

- Typing activity.
- Editing frequency.
- Backspace activity.
- Pauses and hesitation duration.
- Longest inactivity period.
- Hint requests.
- Active coding time.

These behavioral signals contribute to the adaptive scoring system.

### 🔄 Adaptive Interview Engine

The interview dynamically adjusts based on candidate behavior and performance.

| Adaptive Mode | Purpose |
|---|---|
| Testing | Evaluate independent problem-solving ability. |
| Coaching | Provide guidance when behavioral or performance signals indicate difficulty. |
| Reassessment | Evaluate improvement after coaching. |
| Recovery | Observe whether the candidate can independently solve subsequent problems. |

The objective is to identify when a candidate needs assistance and when they are ready to demonstrate independent problem-solving ability.

### ⚙️ Local Java Code Execution
- Execute Java programs locally using Java compiler and runtime processes.
- Compile candidate submissions.
- Execute code against configured test cases.
- Evaluate expected and actual outputs.
- Handle compilation errors, runtime errors, and execution timeouts.
- Distinguish accepted solutions from incorrect submissions.
- Keep hidden test-case information protected.

### 📊 Interview Performance Analytics

Provide a comprehensive interview evaluation based on:

- Behavioral performance.
- Coding performance.
- Combined performance score.
- Test-case results.
- Adaptive mode transitions.
- Candidate progress throughout the interview.

---

## 🛠️ Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React.js, JavaScript |
| UI | CSS, Lucide Icons |
| Code Editor | Monaco Editor |
| Backend | Java, Spring Boot |
| Database | PostgreSQL |
| ORM | Spring Data JPA, Hibernate |
| Authentication | Spring Security, JWT |
| AI Integration | Ollama |
| Code Execution | Java Compiler (`javac`), Java Runtime, ProcessBuilder |
| Build Tools | Maven, npm |
| API Communication | Axios, REST APIs |
| Version Control | Git, GitHub |

---

## 🏗️ System Architecture

```text
                  ┌──────────────────────────┐
                  │       React Frontend     │
                  │                          │
                  │  Admin Dashboard         │
                  │  Candidate Dashboard     │
                  │  Interview Workspace     │
                  │  Code Editor             │
                  │  Performance Analytics   │
                  └────────────┬─────────────┘
                               │
                         REST API / JWT
                               │
                  ┌────────────▼─────────────┐
                  │      Spring Boot         │
                  │                          │
                  │  Authentication          │
                  │  Interview Management    │
                  │  Question Management     │
                  │  Behavior Tracking       │
                  │  Adaptive Scoring        │
                  │  Code Execution          │
                  └──────┬───────────┬───────┘
                         │           │
              ┌──────────▼───┐  ┌────▼────────────┐
              │ PostgreSQL   │  │ Ollama          │
              │              │  │                 │
              │ Users        │  │ Question        │
              │ Sessions     │  │ Generation      │
              │ Questions    │  │ AI Hints        │
              │ Test Cases   │  │                 │
              │ Metrics      │  └─────────────────┘
              │ Results      │
              └──────────────┘

                  ┌──────────────────────┐
                  │ Local Java Execution │
                  │                      │
                  │ javac Compilation    │
                  │ Java Runtime         │
                  │ Test Case Evaluation │
                  └──────────────────────┘
```

---

## 📂 Project Structure

The project is organized into frontend and backend applications.

```text
CognitiveInterview/
│
├── frontend/
│   ├── public/
│   ├── src/
│   │   ├── api/
│   │   ├── assets/
│   │   ├── components/
│   │   ├── context/
│   │   ├── hooks/
│   │   ├── pages/
│   │   ├── services/
│   │   ├── styles/
│   │   └── App.jsx
│   │
│   └── package.json
│
├── backend/
│   └── cognitive-interviewer/
│       ├── src/
│       │   ├── main/
│       │   │   ├── java/
│       │   │   └── resources/
│       │   └── test/
│       └── pom.xml
│
└── README.md
```

*The structure above illustrates the main application organization. Refer to the actual repository for the complete package structure.*

---

## ⚡ Getting Started

### Prerequisites

Install the following tools before running the project:

- Java JDK 17 or compatible configured project version.
- Maven.
- Node.js and npm.
- PostgreSQL.
- Ollama.
- Git.

Verify your installations:

```bash
java -version
javac -version
mvn -version
node -v
npm -v
psql --version
ollama --version
```

### 1. Clone the Repository

```bash
git clone https://github.com/YOUR_USERNAME/Cognitive-Load-Adaptive-Interviewer.git

cd Cognitive-Load-Adaptive-Interviewer
```

### 2. Configure PostgreSQL

Create the application database:

```sql
CREATE DATABASE cognitive_interviewer;
```

Configure your database connection in the backend's `application.properties`:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/cognitive_interviewer
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=false
```

Use your actual database credentials. Do not commit passwords or JWT secrets to GitHub.

### 3. Configure Ollama

Install Ollama from:

https://ollama.com/

Download a model supported by your application:

```bash
ollama pull llama3.2
```

Start Ollama:

```bash
ollama serve
```

Ensure the backend's configured model name matches the model installed locally.

### 4. Run the Spring Boot Backend

Navigate to the backend directory:

```bash
cd backend/cognitive-interviewer
```

Run the application:

```bash
mvn spring-boot:run
```

The backend API is configured to run on:

```text
http://localhost:8080
```

### 5. Run the React Frontend

Open another terminal:

```bash
cd frontend
```

Install dependencies:

```bash
npm install
```

Start the development server:

```bash
npm run dev
```

Open the application:

```text
http://localhost:5173
```

---

## 🧠 How Adaptive Interviewing Works

The adaptive engine uses behavioral and coding-performance signals to understand how candidates approach problems.

### Example Scenario

1. A candidate starts solving a DSA problem.
2. The application records coding activity and editing behavior.
3. If the candidate experiences unusually long pauses or repeated difficulty signals, the adaptive engine evaluates their current state.
4. When appropriate, the interview transitions into coaching mode.
5. AI-generated hints help the candidate understand the problem without immediately revealing the complete solution.
6. The candidate is reassessed through subsequent independent problem-solving.
7. The system evaluates behavioral and coding performance together.

**Important:** A single pause or incorrect submission should not automatically determine a candidate's ability. Adaptive decisions should consider multiple signals, individual baselines, and the candidate's overall progress.

---

## 🔐 Security Considerations

- JWT-based authentication.
- Role-based access for administrative and candidate functionality.
- Candidate ownership validation for interview sessions.
- Backend-side validation of code submissions.
- Execution time limits and output restrictions.
- Protection of hidden test cases.
- Environment-based configuration for credentials and secrets.

Local process execution is intended for a controlled development environment. A production deployment accepting untrusted code requires stronger operating-system-level isolation and sandboxing.

---

## 🎯 Project Goals

The primary goal is to move beyond conventional coding assessments.

Traditional coding platforms mainly answer:

**Can the candidate solve the problem?**

Cognitive-Load Adaptive Interviewer aims to answer additional questions:

- How does the candidate approach unfamiliar problems?
- How consistently can they work independently?
- When do they need guidance?
- How do they respond to hints?
- Can they improve after receiving assistance?
- How effectively can they solve subsequent problems?

By combining behavioral analysis with coding performance, the system aims to provide a more meaningful interview evaluation.

---

## 🔮 Future Enhancements

- Advanced adaptive difficulty selection.
- More programming language execution support.
- Stronger isolated code execution.
- Detailed behavioral analytics and visualizations.
- Improved AI-generated interview feedback.
- Candidate performance comparisons.
- Advanced interviewer and administrator reports.

---


Aspiring Software Engineer | Spring Boot | React | AI Integration

GitHub: https://github.com/ashwanth07012007

---

## 📜 License

This project is developed for educational and demonstration purposes.

---

⭐ If you find this project interesting, consider giving the repository a star!
