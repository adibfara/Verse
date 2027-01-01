[CmdletBinding(PositionalBinding = $false)]
param(
    [Parameter(Position = 0)]
    [string]$Version,

    [ValidateSet("releaseFast", "release", "debug")]
    [string]$Variant = "releaseFast",

    [string]$Device,

    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$GradleArgs
)

$ErrorActionPreference = "Stop"

$repoRoot = $PSScriptRoot
$gradlew = Join-Path $repoRoot "gradlew.bat"

if (-not (Test-Path $gradlew)) {
    Write-Error "gradlew.bat not found at $gradlew"
    exit 1
}

function Resolve-AdbPath {
    $fromPath = Get-Command adb -ErrorAction SilentlyContinue
    if ($fromPath) {
        return $fromPath.Source
    }

    $sdkCandidates = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $sdkCandidates.Add($env:ANDROID_HOME)
    }
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) {
        $sdkCandidates.Add($env:ANDROID_SDK_ROOT)
    }

    $localProps = Join-Path $repoRoot "local.properties"
    if (Test-Path $localProps) {
        foreach ($line in Get-Content $localProps) {
            if ($line -match '^\s*sdk\.dir\s*=\s*(.+)$') {
                $rawSdkDir = $Matches[1].Trim()
                $unescaped = $rawSdkDir -replace '\\:', ':' -replace '\\\\', '\'
                $sdkCandidates.Add($unescaped)
            }
        }
    }

    if (-not [string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) {
        $sdkCandidates.Add((Join-Path $env:LOCALAPPDATA "Android\Sdk"))
    }

    foreach ($sdk in $sdkCandidates) {
        $candidate = Join-Path $sdk "platform-tools\adb.exe"
        if (Test-Path $candidate) {
            return $candidate
        }
    }

    return $null
}

function Get-AdbOnlineDevices {
    param([string]$AdbPath)

    $output = & $AdbPath devices -l
    if ($LASTEXITCODE -ne 0) {
        throw "adb devices failed with exit code $LASTEXITCODE"
    }

    $devices = @()
    foreach ($line in $output) {
        $trimmed = $line.Trim()
        if ([string]::IsNullOrWhiteSpace($trimmed) -or $trimmed.StartsWith("List of devices")) {
            continue
        }
        if ($trimmed -match '^(\S+)\s+device(?:\s+(.*))?$') {
            $serial = $Matches[1]
            $details = if ($Matches.Count -ge 3) { $Matches[2] } else { "" }
            $isWifi = ($serial -like "*_adb-tls-connect._tcp*") -or ($serial -match ':\d+$')
            $devices += [PSCustomObject]@{
                Serial  = $serial
                Details = $details
                IsWifi  = $isWifi
            }
        }
    }
    return $devices
}

$adb = Resolve-AdbPath
if (-not $adb) {
    Write-Error "adb.exe not found on PATH, ANDROID_HOME/ANDROID_SDK_ROOT, or local.properties sdk.dir."
    exit 1
}

if (-not [string]::IsNullOrWhiteSpace($Device)) {
    $currentDevices = @(Get-AdbOnlineDevices -AdbPath $adb)
    $alreadyConnected = $currentDevices | Where-Object { $_.Serial -eq $Device }
    if (-not $alreadyConnected -and ($Device -match ':\d+$')) {
        Write-Host "Connecting to $Device via adb..."
        & $adb connect $Device
        if ($LASTEXITCODE -ne 0) {
            Write-Error "Failed to connect to $Device"
            exit $LASTEXITCODE
        }
    }
}

$onlineDevices = @(Get-AdbOnlineDevices -AdbPath $adb)
if ($onlineDevices.Count -eq 0) {
    Write-Error "No online Android devices found. Connect your phone via Wi-Fi debugging (adb connect <ip:port>) or pass -Device <ip:port>."
    exit 1
}

$targetDevice = $null
if (-not [string]::IsNullOrWhiteSpace($Device)) {
    $targetDevice = $onlineDevices | Where-Object { $_.Serial -eq $Device } | Select-Object -First 1
    if (-not $targetDevice) {
        Write-Error "Device '$Device' is not online. Connected devices: $($onlineDevices.Serial -join ', ')"
        exit 1
    }
} elseif ($onlineDevices.Count -eq 1) {
    $targetDevice = $onlineDevices[0]
} else {
    $wifiDevices = @($onlineDevices | Where-Object { $_.IsWifi })
    if ($wifiDevices.Count -eq 1) {
        $targetDevice = $wifiDevices[0]
    } else {
        Write-Host "Multiple Android devices connected:" -ForegroundColor Yellow
        foreach ($d in $onlineDevices) {
            Write-Host "  $($d.Serial)  $($d.Details)"
        }
        Write-Error "Specify one with -Device <serial>."
        exit 1
    }
}

Write-Host "Target device: $($targetDevice.Serial) $($targetDevice.Details)" -ForegroundColor Cyan

$variantCapitalized = $Variant.Substring(0, 1).ToUpperInvariant() + $Variant.Substring(1)
$gradleTask = ":androidApp:assemble$variantCapitalized"
$applicationId = if ($Variant -eq "debug") { "com.github.adibfara.verse.debug" } else { "com.github.adibfara.verse" }
$mainActivity = "$applicationId/com.github.adibfara.verse.MainActivity"

$previousVersion = $env:VERSE_VERSION
try {
    if ($PSBoundParameters.ContainsKey("Version") -and -not [string]::IsNullOrWhiteSpace($Version)) {
        $env:VERSE_VERSION = $Version
    }

    Push-Location $repoRoot
    try {
        & $gradlew $gradleTask @GradleArgs
        if ($LASTEXITCODE -ne 0) {
            exit $LASTEXITCODE
        }
    } finally {
        Pop-Location
    }
} finally {
    if ($null -eq $previousVersion) {
        Remove-Item Env:VERSE_VERSION -ErrorAction SilentlyContinue
    } else {
        $env:VERSE_VERSION = $previousVersion
    }
}

$apkPath = Join-Path $repoRoot "androidApp\build\outputs\apk\$Variant\androidApp-$Variant.apk"
if (-not (Test-Path $apkPath)) {
    Write-Error "Build succeeded, but expected APK was not found at $apkPath"
    exit 1
}

Write-Host ""
Write-Host "Android APK built successfully:" -ForegroundColor Green
Write-Host "  $apkPath"

Write-Host "Stopping running Verse instance on device..."
& $adb -s $targetDevice.Serial shell am force-stop $applicationId | Out-Null

Write-Host "Installing APK on $($targetDevice.Serial)..."
$installArgs = @("-s", $targetDevice.Serial, "install", "-r")
if ($Variant -eq "debug") {
    $installArgs += "-d"
}
$installArgs += $apkPath

& $adb @installArgs
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Write-Host "Launching Verse ($applicationId)..."
& $adb -s $targetDevice.Serial shell am start -n $mainActivity
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Write-Host "Verse is running on $($targetDevice.Serial)." -ForegroundColor Green
