# The caller supplies the listener owner, active interface address and exact TCP ports.
Import-Module (Join-Path $PSHOME 'Modules\NetSecurity\NetSecurity.psd1')
$ip = @(Get-NetIPAddress -IPAddress $address -ErrorAction SilentlyContinue)
if ($ip.Count -ne 1) { 'UNKNOWN'; return }
$network = @(Get-NetConnectionProfile -InterfaceIndex $ip[0].InterfaceIndex -ErrorAction SilentlyContinue)
if ($network.Count -ne 1) { 'UNKNOWN'; return }
if ($network[0].NetworkCategory -ne 'Private') { 'POLICY_RESTRICTED'; return }
$profile = Get-NetFirewallProfile -PolicyStore ActiveStore -Name Private
if ($profile.Enabled -eq 'False') { 'ALLOWED'; return }
if ($profile.AllowInboundRules -eq 'False') { 'POLICY_RESTRICTED'; return }

function Test-Port([int]$port, [string[]]$filters) {
    foreach ($filter in $filters) {
        if ($filter -eq 'Any' -or $filter -eq [string]$port) { return $true }
        if ($filter -match '^(\d+)-(\d+)$' -and $port -ge [int]$Matches[1] -and $port -le [int]$Matches[2]) {
            return $true
        }
    }
    return $false
}

$rules = @(Get-NetFirewallRule -PolicyStore ActiveStore -Enabled True -Direction Inbound |
    Where-Object { @($_.Profile -split ',\s*') -contains 'Private' -or $_.Profile -eq 'Any' })
$programs = Get-NetFirewallApplicationFilter -PolicyStore ActiveStore | Group-Object InstanceID -AsHashTable -AsString
$allowed = @{}
$uncertainAllows = @{}
$uncertainBlocks = @{}
foreach ($rule in $rules) {
    $key = $rule.InstanceID
    $application = $programs[$key]
    if ($application.Count -ne 1) { 'UNKNOWN'; return }
    $ruleProgram = [Environment]::ExpandEnvironmentVariables([string]$application.Program)
    if ($ruleProgram -notin @('Any', $program)) { continue }
    # App-container rules may publish Program=Any and carry their package on the rule itself.
    if (($application.Package -and $application.Package -ne 'Any') -or $rule.PackageFamilyName) { continue }
    # Associated filter queries are readable from unprivileged sessions that cannot enumerate the whole filter store.
    $portFilter = @($rule | Get-NetFirewallPortFilter)
    if ($portFilter.Count -ne 1) { 'UNKNOWN'; return }
    if ($portFilter.Protocol -notin @('Any', 'TCP', '6', '256')) { continue }
    $affected = @($ports | Where-Object { Test-Port $_ $portFilter.LocalPort })
    if (!$affected.Count) { continue }

    $service = @($rule | Get-NetFirewallServiceFilter)
    $adapter = @($rule | Get-NetFirewallInterfaceFilter)
    $adapterType = @($rule | Get-NetFirewallInterfaceTypeFilter)
    $scope = @($rule | Get-NetFirewallAddressFilter)
    $authorization = @($rule | Get-NetFirewallSecurityFilter)
    if ($service.Count -ne 1 -or $adapter.Count -ne 1 -or $adapterType.Count -ne 1 -or
        $scope.Count -ne 1 -or $authorization.Count -ne 1) { 'UNKNOWN'; return }
    if ($service.Service -ne 'Any') { continue }
    if ('Any' -notin @($adapter.InterfaceAlias) -and $ip[0].InterfaceAlias -notin @($adapter.InterfaceAlias) -and
        !(@($adapter.InterfaceAlias) -match '[*?]')) { continue }
    $localScopeMatches = 'Any' -in @($scope.LocalAddress) -or $address -in @($scope.LocalAddress)
    if (!$localScopeMatches -and !(@($scope.LocalAddress) | Where-Object {
        $parsed = $null
        ![Net.IPAddress]::TryParse($_, [ref]$parsed)
    })) { continue }

    # Partial scopes may already admit the phone, or may block it. Avoid elevating on inconclusive policy.
    $definite = $localScopeMatches -and
        ('Any' -in @($scope.RemoteAddress) -or 'LocalSubnet' -in @($scope.RemoteAddress)) -and
        ('Any' -in @($adapter.InterfaceAlias) -or $ip[0].InterfaceAlias -in @($adapter.InterfaceAlias)) -and
        [string]$adapterType.InterfaceType -in @('Any', '0') -and $portFilter.RemotePort -eq 'Any' -and
        [string]$authorization.Authentication -in @('NotRequired', '0') -and
        [string]$authorization.Encryption -in @('NotRequired', '0') -and
        $authorization.LocalUser -eq 'Any' -and $authorization.RemoteUser -eq 'Any' -and $authorization.RemoteMachine -eq 'Any' -and
        !$rule.PolicyAppId -and !$application.IsNegated
    if ($rule.Action -eq 'Block' -and $definite) { 'POLICY_RESTRICTED'; return }
    foreach ($port in $affected) {
        if ($rule.Action -eq 'Block') { $uncertainBlocks[$port] = $true }
        elseif ($definite) { $allowed[$port] = $true }
        else { $uncertainAllows[$port] = $true }
    }
}

if ($uncertainBlocks.Count) { 'UNKNOWN'; return }
if ($profile.DefaultInboundAction -eq 'Allow' -or $allowed.Count -eq $ports.Count) { 'ALLOWED'; return }
if ($profile.AllowLocalFirewallRules -eq 'False') { 'POLICY_RESTRICTED'; return }
if ($profile.DefaultInboundAction -notin @('Block', 'NotConfigured') -or
    @($ports | Where-Object { $uncertainAllows[$_] -and !$allowed[$_] }).Count) { 'UNKNOWN'; return }
'NEEDS_RULE'
