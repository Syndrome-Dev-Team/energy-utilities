$secretPath = Join-Path $PSScriptRoot 'duckdns-token.txt'
if (-not (Test-Path -LiteralPath $secretPath)) { throw 'Create duckdns-token.txt and add the DuckDNS token' }
$duckToken = (Get-Content -Raw -LiteralPath $secretPath).Trim()
if (-not $duckToken) { throw 'duckdns-token.txt is empty' }
$lanAddress = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction Stop |
    Where-Object { $_.IPAddress -like '192.168.1.*' -and $_.AddressState -eq 'Preferred' } |
    Select-Object -First 1 -ExpandProperty IPAddress
if (-not $lanAddress) { throw 'Physical LAN address 192.168.1.x was not found' }

# Bind discovery to the physical adapter so an active VPN cannot publish its
# exit-node address to DuckDNS and break inbound port forwarding.
$wanIp = (& curl.exe --interface $lanAddress --silent --show-error --fail --noproxy '*' --connect-timeout 15 'https://api.ipify.org').Trim()
if ($wanIp -notmatch '^\d{1,3}(\.\d{1,3}){3}$') { throw "Invalid WAN IP: $wanIp" }
$response = Invoke-RestMethod -Uri "https://www.duckdns.org/update?domains=utilities-electrician&token=$duckToken&ip=$wanIp"
if ($response -ne 'OK') { throw "DuckDNS response: $response" }
"DuckDNS: OK ($wanIp)"
