$ErrorActionPreference = "Stop"
$backendRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$services = @("discovery-server","config-server","user-service","catalog-service","interaction-service","recommendation-service","analytics-service","api-gateway")
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven est introuvable. Installe Maven 3.9+ et vérifie la variable PATH."
}
$javaVersion = (& java -version 2>&1 | Select-Object -First 1)
if ($javaVersion -notmatch '"17\.') {
    Write-Warning "Le projet cible Java 17. Version détectée : $javaVersion"
}
foreach ($service in $services) {
    $command = "Set-Location -LiteralPath '$backendRoot'; mvn -pl $service spring-boot:run"
    Start-Process -FilePath "powershell.exe" -ArgumentList @("-NoExit","-Command",$command)
    Start-Sleep -Seconds 2
}
Write-Host "Fenêtres ouvertes. Attends le démarrage des services avant de tester l'application." -ForegroundColor Green
