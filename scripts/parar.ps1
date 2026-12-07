$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$statePath = Join-Path $projectRoot '.qa/servicos.json'
if (-not (Test-Path -LiteralPath $statePath)) { Write-Output 'Nenhuma execucao registrada.'; exit 0 }
$state = Get-Content -Raw -LiteralPath $statePath | ConvertFrom-Json
$ports = @{ Java=8080; Python=8000; Frontend=5173 }
foreach ($service in @('Java','Python','Frontend')) {
    $record = $state.$service
    if (-not $record) { continue }
    $listener = Get-NetTCPConnection -LocalPort $ports[$service] -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $listener) { continue }
    $processInfo = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
    $related = $processInfo.ProcessId -eq $record.pid -or $processInfo.ParentProcessId -eq $record.pid
    $expected = if ($service -eq 'Java') {
        $processInfo.Name -eq 'java.exe' -and $processInfo.CommandLine.Contains($projectRoot) -and $processInfo.CommandLine.Contains('backend-0.0.1-SNAPSHOT.jar')
    } elseif ($service -eq 'Frontend') {
        $processInfo.Name -eq 'node.exe' -and $processInfo.CommandLine.Contains($projectRoot)
    } else {
        $processInfo.Name -eq 'python.exe' -and $processInfo.CommandLine.Contains('uvicorn') -and $processInfo.CommandLine.Contains('8000')
    }
    if (-not $related -or -not $expected) { throw "Porta de $service ocupada por outro processo; preservado." }
    Stop-Process -Id $processInfo.ProcessId
    Write-Output "$service encerrado."
}
