# UniLens Full-Stack Launcher
# Starts: Qwen3-4B llama-server (8081) -> PDF RAG AI Service (8001) -> Spring Boot Backend (8080) -> Frontend (5500)

$ErrorActionPreference = "Continue"

$BACKEND_DIR = "C:\Users\acer\OneDrive\Desktop\backend"
$FRONTEND_DIR = "C:\Users\acer\OneDrive\Desktop\UniLens"
$AI_DIR = "$BACKEND_DIR\ai-engine"
$LLAMA_EXE = "$AI_DIR\llama\llama-server.exe"
$MODEL_GGUF = "C:\Users\acer\.cache\huggingface\hub\models--Qwen--Qwen3-4B-GGUF\snapshots\bc640142c66e1fdd12af0bd68f40445458f3869b\Qwen3-4B-Q4_K_M.gguf"

Write-Host "=== UniLens Full-Stack Launcher ===" -ForegroundColor Cyan

# 1. Check Neo4j (Desktop DBMS 1bfebe0b-21f5-4f3c-9fb6-46584506fda8)
$NEO4J_DIR = "C:\Users\acer\.Neo4jDesktop2\Data\dbmss\dbms-1bfebe0b-21f5-4f3c-9fb6-46584506fda8"
$NEO4J_JAVA = "C:\Users\acer\.Neo4jDesktop2\Cache\runtime\zulu21.50.19-ca-jre21.0.11-win_x64"

$neo4jPort = Get-NetTCPConnection -LocalPort 7687 -State Listen -ErrorAction SilentlyContinue
if ($neo4jPort) {
    Write-Host "[OK] Neo4j listening on bolt://127.0.0.1:7687 (DBMS 1bfebe0b-21f5-4f3c-9fb6-46584506fda8)" -ForegroundColor Green
} elseif (Test-Path "$NEO4J_DIR\bin\neo4j.bat") {
    Start-Process -FilePath "cmd.exe" -ArgumentList "/c set JAVA_HOME=$NEO4J_JAVA&& set NEO4J_ACCEPT_LICENSE_AGREEMENT=yes&& `"$NEO4J_DIR\bin\neo4j.bat`" console" -WindowStyle Minimized
    Write-Host "[STARTING] Neo4j 2026.08.1 (1bfebe0b-21f5-4f3c-9fb6-46584506fda8) on bolt://127.0.0.1:7687" -ForegroundColor Cyan
} else {
    Write-Host "[WARN] Neo4j DBMS not found at $NEO4J_DIR" -ForegroundColor Yellow
}

# 2. Start Qwen3-4B llama-server (port 8081)
if (-not (Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue)) {
    if ((Test-Path $LLAMA_EXE) -and (Test-Path $MODEL_GGUF)) {
        Start-Process -FilePath $LLAMA_EXE -ArgumentList @("-m", $MODEL_GGUF, "--host", "127.0.0.1", "--port", "8081", "-c", "2048", "-np", "1", "-t", "6", "-ngl", "0", "--reasoning-budget", "0", "--alias", "qwen3-4b") -WindowStyle Minimized
        Write-Host "[STARTING] Qwen3-4B llama-server on http://127.0.0.1:8081" -ForegroundColor Cyan
    } else {
        Write-Host "[WARN] llama-server.exe or Qwen3-4B GGUF not found." -ForegroundColor Yellow
    }
} else {
    Write-Host "[OK] llama-server already running on 8081" -ForegroundColor Green
}

# 3. Start Python PDF RAG AI Service (port 8001)
if (-not (Get-NetTCPConnection -LocalPort 8001 -State Listen -ErrorAction SilentlyContinue)) {
    Start-Process -FilePath "python" -ArgumentList "$AI_DIR\ai_service.py" -WorkingDirectory $AI_DIR -WindowStyle Minimized
    Write-Host "[STARTING] UniLens PDF RAG AI Service on http://127.0.0.1:8001" -ForegroundColor Cyan
} else {
    Write-Host "[OK] AI Service already running on 8001" -ForegroundColor Green
}

# 4. Start Spring Boot Backend (port 8080)
if (-not (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue)) {
    Start-Process -FilePath "cmd.exe" -ArgumentList "/c cd /d `"$BACKEND_DIR`" && mvnw.cmd spring-boot:run" -WindowStyle Minimized
    Write-Host "[STARTING] Spring Boot backend on http://localhost:8080" -ForegroundColor Cyan
} else {
    Write-Host "[OK] Spring Boot backend already running on 8080" -ForegroundColor Green
}

# 5. Start Static Frontend (port 5500)
if (-not (Get-NetTCPConnection -LocalPort 5500 -State Listen -ErrorAction SilentlyContinue)) {
    Start-Process -FilePath "python" -ArgumentList "-m", "http.server", "5500", "--bind", "127.0.0.1", "--directory", $FRONTEND_DIR -WindowStyle Minimized
    Write-Host "[STARTING] UniLens frontend on http://127.0.0.1:5500" -ForegroundColor Cyan
} else {
    Write-Host "[OK] Frontend already running on 5500" -ForegroundColor Green
}

Write-Host ""
Write-Host "Open UniLens: http://127.0.0.1:5500/index.html" -ForegroundColor Green
Write-Host "AI Matchmaker: http://127.0.0.1:5500/match.html" -ForegroundColor Green
