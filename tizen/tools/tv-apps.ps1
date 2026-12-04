# Removes preinstalled partner apps (Delete greyed out on the TV) from a Samsung TV over sdb.
# Needs: TV in Developer mode with this PC's IP, and sdb.exe (comes with Tizen Studio).
#
# Safe by design:
#   - Without -Apply nothing is changed: it only lists the apps and writes tv-apps-<date>.txt.
#   - It removes ONLY the package ids you write in the remove file (default tv-remove.txt), one per line.
#     Apps you installed yourself are never touched unless you put them in that file.
#   - System packages (org.tizen.*, com.samsung.*, Samsung services) and Mawaqit Home / FA IPTV are refused.
#   - It asks for YES, then lists the apps again and shows what is really gone.
# Undo: reinstall the app from the Samsung Apps store, or Settings > Support > Self Diagnosis > Reset Smart Hub
# (that brings all preinstalled apps back, but also removes the apps you installed).
#
# Usage:
#   powershell -ExecutionPolicy Bypass -File tizen\tools\tv-apps.ps1 -TvIp 192.168.1.50          # list only
#   powershell -ExecutionPolicy Bypass -File tizen\tools\tv-apps.ps1 -TvIp 192.168.1.50 -Apply   # remove tv-remove.txt
#   add -Yes to skip the YES question (piping "YES" into powershell -File does not answer it)
param(
  [Parameter(Mandatory = $true)][string]$TvIp,
  [string]$Sdb = "C:\tizen-studio\tools\sdb.exe",
  [string]$RemoveFile = "tv-remove.txt",
  [switch]$Apply,
  [switch]$Yes               # skip the YES question (for unattended runs)
)
$ErrorActionPreference = "Continue"   # sdb writes progress to stderr

# Never removed, whatever the remove file says.
$Keep = @("MwqtHomeTv", "FAIPTVtv01")
$ProtectedPatterns = @(
  '^org\.tizen\.', '^com\.samsung\.', '^org\.volt\.', '^30IKH0OX8U', '^adplatform', '^ZODRT12q2l', '^aQjWjLsPaO',
  '^ContentServiceManager', '^comss', '^hdmicec', '^ise-default', '^lib-ariafw', '^rcr-device', '^rct-service',
  '^ug-', '^d75857a5-', 'netflixlowmem'
)
function Test-Protected([string]$id) {
  if ($Keep -contains $id) { return $true }
  foreach ($p in $ProtectedPatterns) { if ($id -match $p) { return $true } }
  return $false
}

if (-not (Test-Path $Sdb)) { throw "sdb.exe not found at $Sdb (install Tizen Studio or pass -Sdb <path>)" }
$dev = "$TvIp`:26101"
& $Sdb connect $TvIp | Write-Host

function Get-Apps {
  $raw = & $Sdb -s $dev shell 0 applist 2>&1 | ForEach-Object { "$_" }
  $apps = @()
  foreach ($line in $raw) {
    # lines look like:  'Netflix'   'RN1MCdNq8t.Netflix'   (name, app id)
    $q = [regex]::Matches($line, "'([^']*)'") | ForEach-Object { $_.Groups[1].Value }
    $id = $q | Where-Object { $_ -match '^[A-Za-z0-9][\w\-]*\.[\w\-.]+$' -or $_ -match '^[A-Za-z0-9]{10}$' } | Select-Object -Last 1
    if (-not $id) { continue }
    $name = ($q | Where-Object { $_ -ne $id } | Select-Object -First 1)
    $pkg = if ($id -match '^([A-Za-z0-9]{10})\.') { $Matches[1] } else { $id }
    $apps += [pscustomobject]@{ Name = $name; AppId = $id; PkgId = $pkg; Protected = (Test-Protected $pkg) }
  }
  return @{ Raw = $raw; Apps = $apps }
}

$before = Get-Apps
$stamp = Get-Date -Format "yyyyMMdd-HHmm"
$before.Raw | Set-Content -Encoding UTF8 "tv-apps-$stamp.txt"
if (-not $before.Apps) {
  $before.Raw | Write-Host
  throw "Could not read the app list from the TV (see above, saved to tv-apps-$stamp.txt). Nothing was changed."
}
Write-Host ""
Write-Host "Apps that can be removed (store packages; your own apps are in this list too, so pick carefully):"
$before.Apps | Where-Object { -not $_.Protected } | Sort-Object PkgId -Unique | Format-Table PkgId, Name, AppId -AutoSize | Out-String | Write-Host
Write-Host "Full list saved to tv-apps-$stamp.txt (keep it: it is your record of what was on the TV)."

if (-not $Apply) {
  Write-Host ""
  Write-Host "Nothing changed. To remove apps: write their PkgId (first column), one per line, in $RemoveFile,"
  Write-Host "only for apps whose Delete button is greyed out on the TV, then run again with -Apply."
  return
}

if (-not (Test-Path $RemoveFile)) { throw "$RemoveFile not found. Write the PkgIds to remove in it, one per line." }
$wanted = Get-Content $RemoveFile | ForEach-Object { ($_ -replace '#.*$', '').Trim() } | Where-Object { $_ }
$present = $before.Apps | Select-Object -ExpandProperty PkgId -Unique
$todo = @()
foreach ($w in $wanted) {
  if (Test-Protected $w) { Write-Host "SKIP $w : protected (system or Mawaqit/FA IPTV)"; continue }
  if ($present -notcontains $w) { Write-Host "SKIP $w : not on the TV"; continue }
  $todo += $w
}
if (-not $todo) { Write-Host "Nothing to remove."; return }

Write-Host ""
Write-Host "Will remove:"
foreach ($t in $todo) { $n = ($before.Apps | Where-Object { $_.PkgId -eq $t } | Select-Object -First 1).Name; Write-Host "  $t  $n" }
if (-not $Yes) {
  $ans = Read-Host "Remove these apps and their data from the TV? Type YES to continue"
  if ($ans -ne "YES") { Write-Host "Cancelled."; return }
}

foreach ($t in $todo) {
  $res = (& $Sdb -s $dev uninstall $t 2>&1 | ForEach-Object { "$_" }) -join "`n"
  if ($res -notmatch 'val\[ok\]') {
    # older firmware: try the TV's own command with the app id
    $app = ($before.Apps | Where-Object { $_.PkgId -eq $t } | Select-Object -First 1).AppId
    $res += "`n" + ((& $Sdb -s $dev shell 0 vd_appuninstall $app 2>&1 | ForEach-Object { "$_" }) -join "`n")
  }
  Write-Host "--- $t"; Write-Host $res
}

# The TV may answer ok without removing: check with a fresh list.
$after = Get-Apps
$left = $after.Apps | Select-Object -ExpandProperty PkgId -Unique
Write-Host ""
foreach ($t in $todo) {
  if ($left -contains $t) { Write-Host "STILL THERE  $t  (the TV refused this one)" } else { Write-Host "REMOVED      $t" }
}
Write-Host "Restart the TV (hold the power button on the remote until it restarts) to free the memory."
