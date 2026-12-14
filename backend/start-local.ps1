$ErrorActionPreference = "Stop"

$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$aiRoot = Join-Path $backendRoot "ai-service"
$logsDir = Join-Path $backendRoot "logs"
New-Item -ItemType Directory -Force -Path $logsDir | Out-Null

# Technical infrastructure: registry -> configuration -> API entry point.
$technicalServices = @(
    @{ Name = "discovery-server"; Port = 8761 },
    @{ Name = "config-server"; Port = 8888 },
    @{ Name = "api-gateway"; Port = 8080 }
)

# Business services: start providers before consumers.
$businessServices = @(
    @{ Name = "user-service"; Port = 8081 },
    @{ Name = "catalog-service"; Port = 8082 },
    @{ Name = "interaction-service"; Port = 8083 },
    @{ Name = "recommendation-service"; Port = 8084 },
    @{ Name = "analytics-service"; Port = 8085 }
)

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven not found. Install Maven and verify PATH."
}
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    throw "Java not found. Verify JAVA_HOME and PATH."
}

function Test-TcpPort {
    param([string]$HostName = "localhost", [int]$Port)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect($HostName, $Port, $null, $null)
        $connected = $async.AsyncWaitHandle.WaitOne(1000, $false)
        if ($connected -and $client.Connected) {
            $client.EndConnect($async)
            return $true
        }
        return $false
    }
    catch { return $false }
    finally { $client.Close() }
}

function Test-ServiceHealthy {
    param([int]$Port)
    try {
        $health = Invoke-RestMethod -Uri "http://localhost:$Port/actuator/health" -Method Get -TimeoutSec 3
        return ($health.status -eq "UP")
    }
    catch { return $false }
}

function Wait-ServiceHealthy {
    param(
        [Parameter(Mandatory = $true)][string]$ServiceName,
        [Parameter(Mandatory = $true)][int]$Port,
        [int]$TimeoutSeconds = 150
    )
    for ($elapsed = 0; $elapsed -lt $TimeoutSeconds; $elapsed += 2) {
        if (Test-ServiceHealthy -Port $Port) {
            Write-Host "$ServiceName is READY (health UP) on port $Port." -ForegroundColor Green
            return $true
        }
        Start-Sleep -Seconds 2
    }
    Write-Warning "$ServiceName did not become READY within $TimeoutSeconds seconds. Check its PowerShell window and /actuator/health."
    return $false
}

function Start-RecoIAService {
    param(
        [Parameter(Mandatory = $true)][string]$ServiceName,
        [Parameter(Mandatory = $true)][int]$Port,
        [int]$TimeoutSeconds = 150
    )
    $servicePath = Join-Path $backendRoot $ServiceName
    if (-not (Test-Path -LiteralPath $servicePath)) {
        throw "Service folder not found: $servicePath"
    }

    if (Test-TcpPort -Port $Port) {
        Write-Host "$ServiceName already has a process listening on port $Port. Checking health..." -ForegroundColor Yellow
        [void](Wait-ServiceHealthy -ServiceName $ServiceName -Port $Port -TimeoutSeconds 20)
        return
    }

    # Persist complete Maven output while keeping the interactive service window.
    $logFile = Join-Path $logsDir "$ServiceName.log"
    $escapedRoot = $backendRoot.Replace("'", "''")
    $escapedLog = $logFile.Replace("'", "''")

    # Clean-recompile services whose Spring MVC controller parameter bindings
    # were fixed, plus catalog-service to avoid stale compiled classes.
    if ($ServiceName -in @("user-service", "catalog-service", "interaction-service", "recommendation-service")) {
        $mavenCommand = "mvn -pl '$ServiceName' clean spring-boot:run"
    }
    else {
        $mavenCommand = "mvn -pl '$ServiceName' spring-boot:run"
    }

    $command = "Set-Location -LiteralPath '$escapedRoot'; $mavenCommand 2>&1 | Tee-Object -FilePath '$escapedLog' -Append"

    Start-Process -FilePath "powershell.exe" -WorkingDirectory $backendRoot -ArgumentList @(
        "-NoExit", "-ExecutionPolicy", "Bypass", "-Command", $command
    ) | Out-Null

    Write-Host "Starting $ServiceName (port $Port)..." -ForegroundColor Cyan
    [void](Wait-ServiceHealthy -ServiceName $ServiceName -Port $Port -TimeoutSeconds $TimeoutSeconds)
}

function Start-AIService {
    if (-not (Test-Path -LiteralPath $aiRoot)) {
        throw "AI service folder not found: $aiRoot"
    }

    $pythonCommand = Get-Command py -ErrorAction SilentlyContinue
    if ($pythonCommand) {
        $pythonExe = (Get-Command python -ErrorAction SilentlyContinue).Source
        if (-not $pythonExe) { $pythonExe = "python" }
        $venvPython = Join-Path $aiRoot ".venv\Scripts\python.exe"
        if (-not (Test-Path -LiteralPath $venvPython)) {
            Write-Host "Creating AI-service Python environment..." -ForegroundColor Cyan
            Push-Location $aiRoot
            try {
                & py -3.12 -m venv .venv
                if ($LASTEXITCODE -ne 0) { throw "Unable to create Python 3.12 virtual environment." }
            }
            finally { Pop-Location }
        }
    }
    else {
        $venvPython = Join-Path $aiRoot ".venv\Scripts\python.exe"
        if (-not (Test-Path -LiteralPath $venvPython)) {
            throw "Python 3.12 launcher (py) not found. Install Python 3.12, then rerun this script."
        }
    }

    $requirements = Join-Path $aiRoot "requirements.txt"
    if (-not (Test-Path -LiteralPath $requirements)) {
        throw "AI-service requirements file not found: $requirements"
    }

    # Use Start-Process because native Python stderr can terminate Windows PowerShell 5.1
    # when ErrorActionPreference is Stop, even when a missing import is an expected check.
    $checkOut = Join-Path $env:TEMP ("recoia-ai-check-" + $PID + ".out")
    $checkErr = Join-Path $env:TEMP ("recoia-ai-check-" + $PID + ".err")
    try {
        $checkProcess = Start-Process -FilePath $venvPython -ArgumentList '-c "import fastapi; import uvicorn; import grpc"' -Wait -PassThru -WindowStyle Hidden -RedirectStandardOutput $checkOut -RedirectStandardError $checkErr
        if ($checkProcess.ExitCode -ne 0) {
            Write-Host "Installing AI-service Python dependencies from requirements.txt..." -ForegroundColor Cyan
            $pipProcess = Start-Process -FilePath $venvPython -ArgumentList @("-m", "pip", "install", "-r", $requirements) -Wait -PassThru -NoNewWindow
            if ($pipProcess.ExitCode -ne 0) {
                throw "AI-service dependency installation failed (exit code $($pipProcess.ExitCode))."
            }
            $verifyProcess = Start-Process -FilePath $venvPython -ArgumentList '-c "import fastapi; import uvicorn; import grpc"' -Wait -PassThru -WindowStyle Hidden -RedirectStandardOutput $checkOut -RedirectStandardError $checkErr
            if ($verifyProcess.ExitCode -ne 0) {
                $details = ""
                if (Test-Path -LiteralPath $checkErr) { $details = Get-Content -LiteralPath $checkErr -Raw }
                throw "AI-service Python dependencies are still unavailable. $details"
            }
        }
        Write-Host "AI-service Python dependencies are installed." -ForegroundColor Green
    }
    finally {
        Remove-Item -LiteralPath $checkOut, $checkErr -Force -ErrorAction SilentlyContinue
    }

    if (-not (Test-TcpPort -Port 8000)) {
        $apiLog = Join-Path $logsDir "ai-service.log"
        $escapedAiRoot = $aiRoot.Replace("'", "''")
        $escapedPython = $venvPython.Replace("'", "''")
        $escapedApiLog = $apiLog.Replace("'", "''")
        $apiCommand = "Set-Location -LiteralPath '$escapedAiRoot'; & '$escapedPython' -m uvicorn app.main:app --host 127.0.0.1 --port 8000 2>&1 | Tee-Object -FilePath '$escapedApiLog' -Append"
        Start-Process -FilePath "powershell.exe" -WorkingDirectory $aiRoot -ArgumentList @(
            "-NoExit", "-ExecutionPolicy", "Bypass", "-Command", $apiCommand
        ) | Out-Null
    }
    else {
        Write-Host "AI FastAPI already listens on port 8000." -ForegroundColor Yellow
    }

    if (-not (Test-TcpPort -Port 50051)) {
        $grpcLog = Join-Path $logsDir "ai-grpc.log"
        $escapedAiRoot = $aiRoot.Replace("'", "''")
        $escapedPython = $venvPython.Replace("'", "''")
        $escapedGrpcLog = $grpcLog.Replace("'", "''")
        $grpcCommand = "Set-Location -LiteralPath '$escapedAiRoot'; & '$escapedPython' -m app.grpc_server 2>&1 | Tee-Object -FilePath '$escapedGrpcLog' -Append"
        Start-Process -FilePath "powershell.exe" -WorkingDirectory $aiRoot -ArgumentList @(
            "-NoExit", "-ExecutionPolicy", "Bypass", "-Command", $grpcCommand
        ) | Out-Null
    }
    else {
        Write-Host "AI gRPC already listens on port 50051." -ForegroundColor Yellow
    }

    $aiReady = $false
    for ($elapsed = 0; $elapsed -lt 90; $elapsed += 2) {
        try {
            $health = Invoke-RestMethod -Uri "http://localhost:8000/health" -Method Get -TimeoutSec 3
            if ($health.status -eq "UP" -and (Test-TcpPort -Port 50051)) {
                $aiReady = $true
                break
            }
        }
        catch { }
        Start-Sleep -Seconds 2
    }
    if ($aiReady) {
        Write-Host "ai-service is READY (HTTP 8000 + gRPC 50051)." -ForegroundColor Green
    }
    else {
        Write-Warning "ai-service did not become READY. Check its two PowerShell windows."
    }
}

Write-Host ""
Write-Host "========== 1/3: TECHNICAL SERVICES ==========" -ForegroundColor Magenta
foreach ($service in $technicalServices) {
    Start-RecoIAService -ServiceName $service.Name -Port $service.Port
}

Write-Host ""
Write-Host "========== 2/3: AI SERVICE ==========" -ForegroundColor Magenta
Start-AIService

Write-Host ""
Write-Host "========== 3/3: BUSINESS SERVICES ==========" -ForegroundColor Magenta
foreach ($service in $businessServices) {
    Start-RecoIAService -ServiceName $service.Name -Port $service.Port
}

Write-Host ""
Write-Host "Startup sequence finished." -ForegroundColor Green
Write-Host "Eureka: http://localhost:8761" -ForegroundColor Green
Write-Host "API Gateway: http://localhost:8080" -ForegroundColor Green
Write-Host "AI API: http://localhost:8000/docs" -ForegroundColor Green
Write-Host "AI gRPC: localhost:50051" -ForegroundColor Green
Write-Host "Service logs: $logsDir" -ForegroundColor Cyan
Write-Host "Diagnostic: .\diagnose.ps1" -ForegroundColor Cyan
Write-Host "Keep all service PowerShell windows open while using the application." -ForegroundColor Yellow
