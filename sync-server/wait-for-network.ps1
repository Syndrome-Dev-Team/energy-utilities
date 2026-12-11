param(
    [int]$MaxAttempts = 30,
    [int]$DelaySeconds = 10
)

$ErrorActionPreference = 'Stop'
$logPath = Join-Path $PSScriptRoot 'network-wait.log'

for ($attempt = 1; $attempt -le $MaxAttempts; $attempt++) {
    try {
        $result = & (Join-Path $PSScriptRoot 'duckdns-update.ps1')
        "$(Get-Date -Format s) $result after attempt $attempt" | Add-Content -LiteralPath $logPath
        exit 0
    } catch {
        "$(Get-Date -Format s) Network unavailable, attempt $attempt/$MaxAttempts" | Add-Content -LiteralPath $logPath
        if ($attempt -lt $MaxAttempts) { Start-Sleep -Seconds $DelaySeconds }
    }
}

"$(Get-Date -Format s) DuckDNS update deferred to the periodic task" | Add-Content -LiteralPath $logPath
exit 1
