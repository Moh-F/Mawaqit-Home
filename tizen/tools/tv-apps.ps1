# Lists, starts or uninstalls apps on a Samsung TV over sdb (TV in Developer mode with this PC's IP).
# Safe by default: without -Uninstall it only reads. Preinstalled Samsung apps cannot be removed this way;
# the TV refuses them. Use -Uninstall only for apps you installed yourself.
#
# Usage:
#   powershell -ExecutionPolicy Bypass -File tizen\tools\tv-apps.ps1 -TvIp 192.168.1.50            # list apps -> tv-apps.txt
#   powershell -ExecutionPolicy Bypass -File tizen\tools\tv-apps.ps1 -TvIp 192.168.1.50 -Run MwqtHomeTv.MawaqitHome
#   powershell -ExecutionPolicy Bypass -File tizen\tools\tv-apps.ps1 -TvIp 192.168.1.50 -Uninstall <appId>
param(
  [Parameter(Mandatory = $true)][string]$TvIp,
  [string]$Sdb = "C:\tizen-studio\tools\sdb.exe",
  [string]$Run = "",
  [string]$Uninstall = "",
  [string]$Out = "tv-apps.txt"
)
$ErrorActionPreference = "Continue"   # sdb writes progress to stderr
$Keep = @("MwqtHomeTv.MawaqitHome", "FAIPTVtv01.FAIPTV")   # never uninstalled by this script

if (-not (Test-Path $Sdb)) { throw "sdb.exe not found at $Sdb (install Tizen Studio or pass -Sdb <path>)" }
$dev = "$TvIp`:26101"
& $Sdb connect $TvIp | Write-Host
& $Sdb -s $dev capability | Select-String -Pattern "platform_version|profile_name|cpu_arch" | Write-Host

if ($Run) {
  & $Sdb -s $dev shell 0 execute $Run | Write-Host
  return
}

if ($Uninstall) {
  if ($Keep -contains $Uninstall) { throw "$Uninstall is on the keep list; not removing it." }
  $ans = Read-Host "Uninstall $Uninstall from the TV? Its data is deleted too. Type YES to continue"
  if ($ans -ne "YES") { Write-Host "Cancelled."; return }
  $res = & $Sdb -s $dev shell 0 vd_appuninstall $Uninstall 2>&1
  $res | Write-Host
  if (($res -join "`n") -match "(?i)fail|error|not allowed|denied") {
    Write-Host "The TV refused. Preinstalled apps cannot be removed; hide them from Home instead."
  }
  return
}

# Default: read-only list of installed apps, saved to a file for review.
$list = & $Sdb -s $dev shell 0 applist 2>&1
$list | Set-Content -Encoding UTF8 $Out
$list | Write-Host
Write-Host ""
Write-Host "Saved to $Out. To remove an app you installed yourself: -Uninstall <appId>"
