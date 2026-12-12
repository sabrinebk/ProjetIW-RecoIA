$ErrorActionPreference = "Stop"

$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path

# Ordre de démarrage : infrastructure, passerelle, puis services métiers.
$technicalServices = @(
    @{ Name = "discovery-server"; Port = 8761 },
    @{ Name = "config-server"; Port = 8888 },
    @{ Name = "api-gateway"; Port = 8080 }
)

$businessServices = @(
    @{ Name = "user-service"; Port = 8081 },
    @{ Name = "catalog-service"; Port = 8082 },
    @{ Name = "interaction-service"; Port = 8083 },
    @{ Name = "recommendation-service"; Port = 8084 },
    @{ Name = "analytics-service"; Port = 8085 }
)

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven est introuvable. Installe Maven 3.9+ et vérifie la variable PATH."
}
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    throw "Java est introuvable. Vérifie JAVA_HOME et la variable PATH."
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

function Start-RecoIAService {
    param(
        [Parameter(Mandatory = $true)][string]$ServiceName,
        [Parameter(Mandatory = $true)][int]$Port,
        [int]$TimeoutSeconds = 120
    )

    $servicePath = Join-Path $backendRoot $ServiceName
    if (-not (Test-Path -LiteralPath $servicePath)) {
        throw "Service introuvable : $servicePath"
    }

    if (Test-TcpPort -Port $Port) {
        Write-Host "$ServiceName est déjà actif sur le port $Port." -ForegroundColor Yellow
        return
    }

    $command = "Set-Location -LiteralPath '$backendRoot'; mvn -pl '$ServiceName' spring-boot:run"
    Start-Process -FilePath "powershell.exe" -WorkingDirectory $backendRoot -ArgumentList @(
        "-NoExit",
        "-ExecutionPolicy", "Bypass",
        "-Command", $command
    ) | Out-Null

    Write-Host "Démarrage de $ServiceName (port $Port)..." -ForegroundColor Cyan

    for ($second = 1; $second -le $TimeoutSeconds; $second++) {
        Start-Sleep -Seconds 1
        if (Test-TcpPort -Port $Port) {
            Write-Host "$ServiceName est disponible sur le port $Port." -ForegroundColor Green
            return
        }
    }

    Write-Warning "$ServiceName n'a pas ouvert le port $Port après $TimeoutSeconds secondes. Vérifie sa fenêtre PowerShell. Le démarrage des autres services continue."
}

Write-Host ""
Write-Host "========== 1/2 : SERVICES TECHNIQUES ==========" -ForegroundColor Magenta
foreach ($service in $technicalServices) {
    Start-RecoIAService -ServiceName $service.Name -Port $service.Port
}

Write-Host ""
Write-Host "========== 2/2 : SERVICES MÉTIERS ==========" -ForegroundColor Magenta
foreach ($service in $businessServices) {
    Start-RecoIAService -ServiceName $service.Name -Port $service.Port
}

Write-Host ""
Write-Host "Séquence de démarrage terminée." -ForegroundColor Green
Write-Host "Eureka : http://localhost:8761" -ForegroundColor Green
Write-Host "API Gateway : http://localhost:8080" -ForegroundColor Green
Write-Host "Ne ferme pas les fenêtres PowerShell des services." -ForegroundColor Yellow
