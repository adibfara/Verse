param(
    [string]$Version,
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

$runningVerse = @(Get-Process -Name "Verse" -ErrorAction SilentlyContinue)
if ($runningVerse.Count -gt 0) {
    Write-Host "Closing running Verse instance..."
    foreach ($proc in $runningVerse) {
        if (-not $proc.HasExited) {
            $null = $proc.CloseMainWindow()
        }
    }

    $deadline = (Get-Date).AddSeconds(5)
    while ((Get-Date) -lt $deadline) {
        $stillRunning = @($runningVerse | Where-Object { -not $_.HasExited })
        if ($stillRunning.Count -eq 0) {
            break
        }
        Start-Sleep -Milliseconds 100
    }

    $stillRunning = @($runningVerse | Where-Object { -not $_.HasExited })
    if ($stillRunning.Count -gt 0) {
        $stillRunning | Stop-Process -Force -ErrorAction SilentlyContinue
        $stillRunning | Wait-Process -ErrorAction SilentlyContinue
    }
}

$previousVersion = $env:VERSE_VERSION
try {
    if ($PSBoundParameters.ContainsKey("Version") -and -not [string]::IsNullOrWhiteSpace($Version)) {
        $env:VERSE_VERSION = $Version
    }

    Push-Location $repoRoot
    try {
        & $gradlew ":desktopApp:createDistributable" @GradleArgs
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

$exePath = Join-Path $repoRoot "desktopApp\build\compose\binaries\main\app\Verse\Verse.exe"
if (-not (Test-Path $exePath)) {
    Write-Error "Build succeeded, but expected executable was not found at $exePath"
    exit 1
}

Write-Host ""
Write-Host "Windows executable built successfully:" -ForegroundColor Green
Write-Host "  $exePath"
Write-Host "Launching Verse..."
Start-Process -FilePath $exePath
