$ErrorActionPreference = "Stop"

$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path

# Start technical services first, then business services.
$technicalServices = @(
    @{ Name = "discovery-server"; Port = 8761 },
    @{ Name = "api-gateway"; Port = 8080 },
    @{ Name = "config-server"; Port = 8888 }
)

$businessServices = @(
    @{ Name = "analytics-service"; Port = 8085 },
    @{ Name = "catalog-service"; Port = 8082 },
    @{ Name = "interaction-service"; Port = 8083 },
    @{ Name = "recommendation-service"; Port = 8084 },
    @{ Name = "user-service"; Port = 8081 }
)

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven not found. Install Maven 3.9+ and verify PATH."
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
    catch {
        return $false
    }
    finally {
        $client.Close()
    }
}

function Test-ServiceHealthy {
    param([int]$Port)

    try {
        $health = Invoke-RestMethod -Uri "http://localhost:$Port/actuator/health" -Method Get -TimeoutSec 3
        return ($health.status -eq "UP")
    }
    catch {
        return $false
    }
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

    $command = "Set-Location -LiteralPath '$backendRoot'; mvn -pl '$ServiceName' spring-boot:run"
    Start-Process -FilePath "powershell.exe" -WorkingDirectory $backendRoot -ArgumentList @(
        "-NoExit",
        "-ExecutionPolicy", "Bypass",
        "-Command", $command
    ) | Out-Null

    Write-Host "Starting $ServiceName (port $Port)..." -ForegroundColor Cyan
    [void](Wait-ServiceHealthy -ServiceName $ServiceName -Port $Port -TimeoutSeconds $TimeoutSeconds)
}

Write-Host ""
Write-Host "========== 1/2: TECHNICAL SERVICES ==========" -ForegroundColor Magenta
foreach ($service in $technicalServices) {
    Start-RecoIAService -ServiceName $service.Name -Port $service.Port
}

Write-Host ""
Write-Host "========== 2/2: BUSINESS SERVICES ==========" -ForegroundColor Magenta
foreach ($service in $businessServices) {
    Start-RecoIAService -ServiceName $service.Name -Port $service.Port
}

Write-Host ""
Write-Host "Startup sequence finished." -ForegroundColor Green
Write-Host "Eureka: http://localhost:8761" -ForegroundColor Green
Write-Host "API Gateway: http://localhost:8080" -ForegroundColor Green
Write-Host "Keep the PowerShell windows open while using the application." -ForegroundColor Yellow
