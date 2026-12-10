# This fixed command runs elevated with validated, data-only parameters from the unprivileged runtime.
try {
    if ([DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds() -ge $deadline) { exit 1 }
    $env:PSModulePath = Join-Path $PSHOME 'Modules'
    Import-Module (Join-Path $PSHOME 'Modules\NetSecurity\NetSecurity.psd1')
    if ((Get-Process -Id $ownerId).Path -ine $program) { exit 1 }
    $ip = @(Get-NetIPAddress -IPAddress $address)
    if ($ip.Count -ne 1) { exit 1 }
    $network = @(Get-NetConnectionProfile -InterfaceIndex $ip[0].InterfaceIndex)
    if ($network.Count -ne 1 -or $network[0].NetworkCategory -ne 'Private') { exit 1 }
    $listeners = @(Get-NetTCPConnection -OwningProcess $ownerId -State Listen |
        Where-Object { $_.LocalAddress -in @($address, '0.0.0.0', '::') })
    if (@($ports | Where-Object { $_ -notin $listeners.LocalPort }).Count) { exit 1 }

    $settings = @{
        Name = $ruleName
        Enabled = 'True'
        Profile = 'Private'
        Direction = 'Inbound'
        Action = 'Allow'
        Protocol = 'TCP'
        Program = $program
        LocalPort = [string[]]$ports
        RemoteAddress = 'LocalSubnet'
        PolicyStore = 'PersistentStore'
    }
    if (Get-NetFirewallRule -Name $ruleName -PolicyStore PersistentStore -ErrorAction SilentlyContinue) {
        Set-NetFirewallRule @settings | Out-Null
    } else {
        New-NetFirewallRule @settings -DisplayName 'KNet device LAN access' | Out-Null
    }
    exit 0
} catch {
    exit 1
}
