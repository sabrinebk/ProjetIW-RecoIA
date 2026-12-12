$ErrorActionPreference = "Stop"

$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path

$services = @(
    "discovery-server",
    "config-server",
    "user-service",
    "catalog-service",
    "interaction-service",
    "recommendation-service",
    "analytics-service",
    "api-gateway"
)

# Vérifications préalables
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven est introuvable. Installe Maven 3.9+ et vérifie la variable PATH."
}

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    throw "Java est introuvable. Vérifie JAVA_HOME et la variable PATH."
}

function Start-RecoIAService {
    param(
        [Parameter(Mandatory = $true)]
        [string]$ServiceName
    )

    $servicePath = Join-Path $backendRoot $ServiceName
    if (-not (Test-Path -LiteralPath $servicePath)) {
        throw "Service introuvable : $servicePath"
    }

    $command = "Set-Location -LiteralPath '$backendRoot'; mvn -pl '$ServiceName' spring-boot:run"

    Start-Process -FilePath "powershell.exe" -WorkingDirectory $backendRoot -ArgumentList @(
        "-NoExit",
        "-ExecutionPolicy", "Bypass",
        "-Command", $command
    )

    Write-Host "Démarrage demandé : $ServiceName" -ForegroundColor Cyan
}

# Eureka doit démarrer en premier pour recevoir les enregistrements.
Start-RecoIAService -ServiceName "discovery-server"

Write-Host "Attente de la disponibilité d'Eureka..." -ForegroundColor Yellow
$eurekaReady = $false

for ($attempt = 1; $attempt -le 60; $attempt++) {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:8761/actuator/health" -UseBasicParsing -TimeoutSec 2
        if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 300) {
            $eurekaReady = $true
            break
        }
    }
    catch {
        Start-Sleep -Seconds 2
    }
}

if ($eurekaReady) {
    Write-Host "Eureka est disponible." -ForegroundColor Green
}
else {
    Write-Warning "Eureka ne répond pas encore. Vérifie sa fenêtre avant de continuer."
}

# Config Server, services métier, puis API Gateway.
for ($i = 1; $i -lt $services.Count; $i++) {
    Start-RecoIAService -ServiceName $services[$i]
    Start-Sleep -Seconds 3
}

Write-Host ""
Write-Host "Les 8 fenêtres des microservices ont été lancées." -ForegroundColor Green
Write-Host "Registre Eureka : http://localhost:8761" -ForegroundColor Green
Write-Host "Ne ferme pas les fenêtres PowerShell des services pendant les tests." -ForegroundColor Yellow
