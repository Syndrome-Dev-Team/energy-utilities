$ErrorActionPreference = 'SilentlyContinue'
$serverRoot = $PSScriptRoot
$env:APPDATA = Join-Path $serverRoot 'runtime'

$apiRunning = $false
try {
    $health = Invoke-RestMethod -Uri 'http://127.0.0.1:8787/health' -TimeoutSec 2
    $apiRunning = $health.ok -eq $true
} catch {}

if (-not $apiRunning) {
    Start-Process -FilePath 'node.exe' -ArgumentList 'server.mjs' -WorkingDirectory $serverRoot -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $serverRoot 'api.out.log') `
        -RedirectStandardError (Join-Path $serverRoot 'api.err.log')
}

Start-Process -FilePath 'powershell.exe' -WindowStyle Hidden -WorkingDirectory $serverRoot -ArgumentList @(
    '-NoProfile', '-NonInteractive', '-WindowStyle', 'Hidden', '-ExecutionPolicy', 'Bypass',
    '-File', (Join-Path $serverRoot 'wait-for-network.ps1'), '-MaxAttempts', '60', '-DelaySeconds', '10'
)

$caddyRunning = $false
try {
    Invoke-RestMethod -Uri 'http://127.0.0.1:2019/config/' -TimeoutSec 2 | Out-Null
    $caddyRunning = $true
} catch {}

if (-not $caddyRunning) {
    $caddy = Start-Process -FilePath (Join-Path $serverRoot 'bin\caddy.exe') -ArgumentList @('run','--config','Caddyfile') `
        -WorkingDirectory $serverRoot -WindowStyle Hidden -PassThru -Wait `
        -RedirectStandardOutput (Join-Path $serverRoot 'caddy.out.log') `
        -RedirectStandardError (Join-Path $serverRoot 'caddy.err.log')
    exit $caddy.ExitCode
}
