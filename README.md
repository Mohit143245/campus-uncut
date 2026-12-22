# 🎓 Campus Uncut

### See Beyond the Brochure. Discover the Reality.

**Campus Uncut** is an AI-powered college discovery and transparency platform designed to help students make informed decisions about higher education.

College websites often showcase rankings, placements, infrastructure, and achievements. But students need more than promotional information. They need authentic student experiences, transparent institutional data, and reliable insights before choosing a college.

Campus Uncut aims to bridge that gap.

At its core is **UniLens**, a platform that brings college information, student reviews, institutional data, and AI-powered recommendations together in one place.

---

## 🚀 Vision

To make college selection more transparent, informed, and student-centric by bringing institutional facts and real student experiences together.

## ✨ Key Features

### 🔍 College Discovery
- Explore colleges and universities.
- Search and discover institutions using relevant information.
- Access college profiles and institutional details.
- Explore available academic and institutional data.

### ⭐ Student Reviews & Transparency
- Student-driven college reviews.
- Real-world perspectives beyond promotional claims.
- Review-based insights into college experiences.
- A platform focused on transparency and accountability.

### ⚖️ College Comparison
- Compare colleges using available institutional information.
- Evaluate different aspects before making admission decisions.
- Make more informed choices based on available evidence.

### 🧠 Brahmastra AI
Meet **Brahmastra**, the AI intelligence layer behind UniLens.

Brahmastra is designed to make college discovery more conversational and intelligent.

Its planned capabilities include:
- Answering questions about colleges and universities.
- Helping students discover suitable institutions.
- Providing insights using institutional datasets.
- Supporting AI-powered college recommendations.
- Connecting structured college information with natural-language queries.

### 📊 Data-Driven Intelligence
- Integration of institutional datasets.
- AISHE-based college and university information.
- Structured institutional data for better discovery.
- A foundation for evidence-based college insights.

---

## 🛠️ Technology Stack

| Component | Technologies |
|---|---|
| Frontend | HTML5, CSS3, JavaScript |
| Backend | Java, Spring Boot |
| Database | Neo4j |
| AI Engine | Python, llama.cpp |
| AI Model | Qwen3 |
| Data Sources | AISHE datasets |
| Version Control | Git & GitHub |

---

## 📁 Project Structure

```text
campus-uncut/
│
├── frontend/
│   ├── data/
│   ├── index.html
│   ├── college.html
│   ├── compare.html
│   ├── match.html
│   ├── review.html
│   ├── reviews.html
│   ├── script.js
│   └── style.css
│
├── backend/
│   ├── ai-engine/
│   ├── src/
│   │   └── main/
│   │       ├── java/
│   │       └── resources/
│   ├── pom.xml
│   └── mvnw
│
└── README.md
```

---

## ⚙️ Getting Started

### Prerequisites

Make sure you have the following installed:

- Java Development Kit (JDK 21 or compatible)
- Maven (or use the included Maven Wrapper)
- Python
- Neo4j Database
- Git
- A modern web browser

### 1. Clone the Repository

```bash
git clone https://github.com/Mohit143245/campus-uncut.git
```

```bash
cd campus-uncut
```

### 2. Start the Frontend

Navigate to the frontend directory:

```bash
cd frontend
```

Open `index.html` using a local development server such as VS Code Live Server.

Alternatively, use the provided startup scripts where supported.

### 3. Start the Backend

Open another terminal:

```bash
cd backend
```

Run the Spring Boot application:

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

### 4. Configure Neo4j

Start your Neo4j database and configure its connection details in the backend configuration.

Make sure database credentials are stored securely and are not committed to GitHub.

### 5. Configure the AI Engine

The AI engine uses Python and llama.cpp for local model inference.

Configure the required model, service dependencies, and connection settings before starting the AI service.

Refer to the `backend/ai-engine/` directory for implementation details.

---

## 🗺️ Development Roadmap

- [x] Initial frontend development.
- [x] Spring Boot backend foundation.
- [x] Neo4j database integration.
- [x] Institutional dataset integration.
- [x] Initial AI engine setup.
- [ ] Complete Brahmastra AI integration.
- [ ] Improve AI-powered college recommendations.
- [ ] Expand student review intelligence.
- [ ] Enhance college comparison and discovery.
- [ ] Complete college profiles and campus navigation.
- [ ] Testing, optimization, and deployment.

*Roadmap items reflect ongoing development and may change.*

---

## 🔐 Transparency & Data Integrity

Campus Uncut aims to distinguish between institutional information and student-reported experiences.

The long-term goal is to make information easier to verify, understand, and compare.

Institutional datasets, student reviews, and AI-generated insights should not be treated as interchangeable sources of truth.

---

## 🤝 Contributing

Contributions, suggestions, and constructive feedback are welcome.

If you would like to contribute:

1. Fork this repository.
2. Create a feature branch.
3. Make your changes.
4. Submit a pull request.

Please keep contributions focused, documented, and maintainable.

---

## 👨‍💻 Developer

**Mohit Singh**

Computer Applications Student | Software Development Enthusiast

GitHub: [@Mohit143245](https://github.com/Mohit143245)

---

## 📜 License

A license has not yet been specified. Please check the repository for licensing information before reusing or distributing this project's code.

---

<p align="center">

**Campus Uncut — Because choosing a college deserves the complete picture.**

</p>
