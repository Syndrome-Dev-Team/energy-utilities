$ErrorActionPreference = 'Stop'
$serverRoot = $PSScriptRoot
$currentUser = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name

$serverAction = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument "-NoProfile -NonInteractive -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$serverRoot\run-server-hidden.ps1`""
$serverTrigger = New-ScheduledTaskTrigger -AtLogOn -User $currentUser
$serverPrincipal = New-ScheduledTaskPrincipal -UserId $currentUser -LogonType Interactive -RunLevel Highest
$serverSettings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable -RestartCount 10 -RestartInterval (New-TimeSpan -Minutes 1)
Register-ScheduledTask -TaskName 'Utilities Electrician Server' -Action $serverAction -Trigger $serverTrigger -Principal $serverPrincipal -Settings $serverSettings -Force | Out-Null

$dnsAction = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$serverRoot\wait-for-network.ps1`" -MaxAttempts 18 -DelaySeconds 10"
$dnsTrigger = New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes 5)
$dnsPrincipal = New-ScheduledTaskPrincipal -UserId $currentUser -LogonType Interactive -RunLevel Highest
$dnsSettings = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable
Register-ScheduledTask -TaskName 'Utilities Electrician DuckDNS' -Action $dnsAction -Trigger $dnsTrigger -Principal $dnsPrincipal -Settings $dnsSettings -Force | Out-Null

Write-Output 'Autostart tasks installed.'
