$ErrorActionPreference = "Continue"

$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$logsDir = Join-Path $backendRoot "logs"
$report = Join-Path $logsDir "diagnostic-summary.txt"
New-Item -ItemType Directory -Force -Path $logsDir | Out-Null

"========== RECOIA DIAGNOSTIC ==========" | Set-Content -LiteralPath $report
"Date : $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" | Add-Content -LiteralPath $report
"Machine : $env:COMPUTERNAME" | Add-Content -LiteralPath $report

function Add-ReportLine {
    param([string]$Text)
    $Text | Tee-Object -FilePath $report -Append
}

Add-ReportLine ([Environment]::NewLine + "========== TCP PORTS ==========")
$services = @(
    @{Name="Discovery"; Port=8761},
    @{Name="Config Server"; Port=8888},
    @{Name="API Gateway"; Port=8080},
    @{Name="User Service"; Port=8081},
    @{Name="Catalog Service"; Port=8082},
    @{Name="Interaction Service"; Port=8083},
    @{Name="Recommendation Service"; Port=8084},
    @{Name="Analytics Service"; Port=8085},
    @{Name="AI HTTP"; Port=8000},
    @{Name="AI gRPC"; Port=50051}
)

foreach ($service in $services) {
    $open = Test-NetConnection -ComputerName "localhost" -Port $service.Port -InformationLevel Quiet -WarningAction SilentlyContinue
    $state = if ($open) { "OPEN" } else { "CLOSED" }
    Add-ReportLine ("{0,-27} {1,-7} port={2}" -f $service.Name, $state, $service.Port)
}

Add-ReportLine ([Environment]::NewLine + "========== HTTP HEALTH ENDPOINTS ==========")
$healthEndpoints = @(
    @{Name="User Service"; Url="http://localhost:8081/actuator/health"},
    @{Name="Catalog Service"; Url="http://localhost:8082/actuator/health"},
    @{Name="Interaction Service"; Url="http://localhost:8083/actuator/health"},
    @{Name="Recommendation Service"; Url="http://localhost:8084/actuator/health"},
    @{Name="Analytics Service"; Url="http://localhost:8085/actuator/health"},
    @{Name="API Gateway"; Url="http://localhost:8080/actuator/health"},
    @{Name="AI HTTP"; Url="http://localhost:8000/health"}
)

foreach ($endpoint in $healthEndpoints) {
    try {
        $response = Invoke-RestMethod -Uri $endpoint.Url -Method Get -TimeoutSec 5
        $status = if ($response.status) { $response.status } else { "HTTP OK" }
        Add-ReportLine ("{0,-27} {1}" -f $endpoint.Name, $status)
        if ($response.status -and $response.status -ne "UP") {
            ($response | ConvertTo-Json -Depth 8) | Add-Content -LiteralPath $report
        }
    }
    catch {
        Add-ReportLine ("{0,-27} ERROR: {1}" -f $endpoint.Name, $_.Exception.Message)
        if ($_.ErrorDetails.Message) {
            Add-ReportLine ("Response: " + $_.ErrorDetails.Message)
        }
    }
}

Add-ReportLine ([Environment]::NewLine + "========== RECENT BACKEND ERRORS ==========")
$logFiles = Get-ChildItem -LiteralPath $logsDir -Filter "*.log" -File -ErrorAction SilentlyContinue
if (-not $logFiles) {
    Add-ReportLine "No service log files found. Stop and restart services using backend/start-local.ps1."
}
else {
    foreach ($file in $logFiles) {
        Add-ReportLine ([Environment]::NewLine + "--- $($file.Name) ---")
        $matches = Get-Content -LiteralPath $file.FullName -Tail 2000 -ErrorAction SilentlyContinue | Select-String -Pattern "ERROR|FATAL|Exception|Caused by:|Traceback|FAILED|Connection refused|Communications link failure|Access denied|Unknown database|timed out|TimeoutException" | Select-Object -Last 100
        if ($matches) {
            foreach ($match in $matches) {
                Add-ReportLine $match.Line
            }
        }
        else {
            Add-ReportLine "No matching error lines in the last 2000 log lines."
        }
    }
}

Add-ReportLine ([Environment]::NewLine + "========== LOG FILES ==========")
foreach ($file in $logFiles) {
    Add-ReportLine ("{0} | {1:N1} KB | modified {2}" -f $file.Name, ($file.Length / 1KB), $file.LastWriteTime)
}

Add-ReportLine ([Environment]::NewLine + "Diagnostic report generated: $report")
Write-Host ""
Write-Host "Diagnostic terminé." -ForegroundColor Green
Write-Host "Rapport : $report" -ForegroundColor Cyan
Write-Host "Le rapport ne contient que les dernières erreurs détectées, pas l'intégralité des consoles." -ForegroundColor Yellow
notepad $report
