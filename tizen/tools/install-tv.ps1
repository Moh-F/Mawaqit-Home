# Installs (or updates) Mawaqit Home on a Samsung TV from the newest GitHub release.
# Needs: TV in Developer mode with this PC's IP, and sdb.exe (comes with Tizen Studio).
# Usage:  powershell -ExecutionPolicy Bypass -File tizen\tools\install-tv.ps1 -TvIp 192.168.1.50
param(
  [Parameter(Mandatory = $true)][string]$TvIp,
  [string]$Repo = "Moh-F/Mawaqit-Home",
  [string]$Sdb = "C:\tizen-studio\tools\sdb.exe",
  [string]$Wgt = "",          # optional: a local signed .wgt instead of the newest release
  [switch]$Trial           # the newest trial build (tizen-trial-v*) instead of the newest release
)
$ErrorActionPreference = "Continue"   # sdb writes progress to stderr; failures are checked below
$AppId = "MwqtHomeTv.MawaqitHome"
$TmpOnTv = "/home/owner/share/tmp/sdk_tools/tmp/"

if (-not (Test-Path $Sdb)) { throw "sdb.exe not found at $Sdb (install Tizen Studio or pass -Sdb <path>)" }

if (-not $Wgt) {
  Write-Host "Looking for the newest Samsung TV release of $Repo ..."
  $rels = Invoke-RestMethod "https://api.github.com/repos/$Repo/releases?per_page=30" -Headers @{ "User-Agent" = "mawaqit-home-installer" }
  # The API lists releases by creation date, not by version: pick the highest version with a .wgt
  $prefix = if ($Trial) { "tizen-trial-v" } else { "tizen-v" }
  $rel = $rels |
    Where-Object { $_.tag_name -match "^$prefix(\d+(\.\d+){1,3})`$" -and -not $_.draft -and ($_.assets | Where-Object { $_.name -like "*.wgt" }) } |
    Sort-Object { [version]($_.tag_name -replace "^$prefix", "") } -Descending |
    Select-Object -First 1
  if (-not $rel) { throw "No $prefix* release found yet" }
  $asset = $rel.assets | Where-Object { $_.name -like "*.wgt" } | Select-Object -First 1
  $Wgt = Join-Path $env:TEMP $asset.name
  Write-Host "Downloading $($rel.tag_name): $($asset.name)"
  Invoke-WebRequest $asset.browser_download_url -OutFile $Wgt -UseBasicParsing
}

$dev = "$TvIp`:26101"
& $Sdb connect $TvIp | Write-Host
& $Sdb -s $dev push $Wgt "$TmpOnTv" | Write-Host
$name = Split-Path $Wgt -Leaf
$out = & $Sdb -s $dev shell 0 vd_appinstall $AppId "$TmpOnTv$name" 2>&1
$out | Write-Host
if (($out -join "`n") -match "(?i)fail|error") { throw "Install failed (see the lines above). Is this TV's DUID in the distributor certificate?" }
& $Sdb -s $dev shell 0 rmfile | Out-Null
& $Sdb -s $dev shell 0 was_execute $AppId | Write-Host   # "execute" does not start a web app on Tizen 3.0 (UE50MU6170)
Write-Host "Mawaqit Home installed and started on $TvIp"
