param(
    [string]$ExePath = "",
    [int]$Runs = 10,
    [int]$WarmupRuns = 2,
    [int]$TimeoutSeconds = 30,
    [string]$Label = "run",
    [string]$OutputDir = "",
    [switch]$ForceCloseRunning
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($ExePath)) {
    $candidates = @(
        (Join-Path $repoRoot "desktopApp\build\compose\binaries\main\app\Verse\Verse.exe"),
        (Join-Path $repoRoot "desktopApp\build\compose\binaries\main-release\app\Verse\Verse.exe")
    )
    $ExePath = $candidates | Where-Object { Test-Path $_ } | Select-Object -First 1
}
if ([string]::IsNullOrWhiteSpace($ExePath) -or -not (Test-Path $ExePath)) {
    Write-Error "Verse executable not found. Build it first with :desktopApp:createDistributable or pass -ExePath."
    exit 1
}
$ExePath = (Resolve-Path $ExePath).Path
if ([string]::IsNullOrWhiteSpace($OutputDir)) {
    $OutputDir = Join-Path $repoRoot "build\startup-benchmark"
}
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null

$running = @(Get-Process -Name "Verse" -ErrorAction SilentlyContinue | Where-Object { -not $_.HasExited })
if ($running.Count -gt 0) {
    if (-not $ForceCloseRunning) {
        Write-Error "Verse is already running. Close it first or pass -ForceCloseRunning."
        exit 1
    }
    foreach ($process in $running) {
        Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
        Wait-Process -Id $process.Id -Timeout 5 -ErrorAction SilentlyContinue
    }
}

function Wait-ForExit {
    param([System.Diagnostics.Process]$Process)
    $deadline = (Get-Date).AddSeconds(5)
    while ((Get-Date) -lt $deadline) {
        $Process.Refresh()
        if ($Process.HasExited) { return }
        Start-Sleep -Milliseconds 20
    }
}

function Invoke-VerseLaunch {
    param(
        [int]$RunIndex,
        [bool]$Warmup
    )

    $logFile = Join-Path $OutputDir ("startup-{0}-{1:D2}.log" -f $Label, $RunIndex)
    if (Test-Path $logFile) { Remove-Item -Path $logFile -Force }

    $previousLog = $env:VERSE_STARTUP_LOG_FILE
    $env:VERSE_STARTUP_LOG_FILE = $logFile
    try {
        $wall = [System.Diagnostics.Stopwatch]::StartNew()
        $process = Start-Process -FilePath $ExePath -PassThru
        $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
        $content = $null
        while ((Get-Date) -lt $deadline) {
            if (Test-Path $logFile) {
                try {
                    $text = Get-Content -Path $logFile -Raw -ErrorAction Stop
                    if ($text -and $text.Contains("first_content_drawn")) {
                        $content = $text
                        break
                    }
                } catch {
                }
            }
            $process.Refresh()
            if ($process.HasExited) { break }
            Start-Sleep -Milliseconds 10
        }
        $wall.Stop()

        if (-not $content) {
            if (-not $process.HasExited) {
                Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
                Wait-ForExit -Process $process
            }
            throw "Run $RunIndex timed out waiting for first_content_drawn (log: $logFile)"
        }

        if (-not $process.HasExited) {
            Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
            Wait-ForExit -Process $process
        }

        $totalMs = $null
        if ($content -match 'total_ms\s*:\s*(\d+)') {
            $totalMs = [int]$Matches[1]
        }

        $phases = @{}
        foreach ($line in ($content -split "`r?`n")) {
            if ($line -match '^\s+([A-Za-z0-9_]+)\s*:\s+\+(\d+)\s+ms.*\(total\s+(\d+)\s+ms\)') {
                $phases[$Matches[1]] = [int]$Matches[3]
            } elseif ($line -match '^\s+([A-Za-z0-9_]+)\s*:\s+\+(\d+)\s+ms') {
                $phases[$Matches[1]] = [int]$Matches[2]
            } elseif ($line -match '^\s+process_to_first_mark\s*:\s*(\d+)\s+ms') {
                $phases["process_to_first_mark"] = [int]$Matches[1]
            }
        }

        return [PSCustomObject]@{
            Run = $RunIndex
            Warmup = $Warmup
            TotalMs = $totalMs
            WallMs = [int]$wall.ElapsedMilliseconds
            ProcessToMain = $phases["process_to_first_mark"]
            MainEnter = $phases["main_enter"]
            DiReady = $phases["di_ready"]
            WindowComposed = $phases["window_composed"]
            PreloadDone = $phases["preload_done"]
            PreloadRootDone = $phases["preload_root_done"]
            PreloadNoteDone = $phases["preload_note_done"]
            WorkspaceComposed = $phases["workspace_composed"]
            FirstNotePublished = $phases["first_note_published"]
            WindowFrameDrawn = $phases["window_frame_drawn"]
            FirstContentDrawn = $phases["first_content_drawn"]
            LogFile = $logFile
        }
    } finally {
        if ($null -eq $previousLog) {
            Remove-Item Env:VERSE_STARTUP_LOG_FILE -ErrorAction SilentlyContinue
        } else {
            $env:VERSE_STARTUP_LOG_FILE = $previousLog
        }
    }
}

Write-Host "Benchmarking $ExePath"
Write-Host "Warmup runs: $WarmupRuns, measured runs: $Runs"

for ($i = 1; $i -le $WarmupRuns; $i++) {
    $null = Invoke-VerseLaunch -RunIndex $i -Warmup $true
}
Write-Host "Warmup complete."

$records = @()
for ($i = 1; $i -le $Runs; $i++) {
    $record = Invoke-VerseLaunch -RunIndex $i -Warmup $false
    $records += $record
    Write-Host ("Run {0:D2}: total={1} ms, first_note={2} ms, first_content={3} ms" -f $record.Run, $record.TotalMs, $record.FirstNotePublished, $record.FirstContentDrawn)
}

function Get-Median {
    param([double[]]$Values)
    $sorted = $Values | Sort-Object
    $count = $sorted.Count
    if ($count -eq 0) { return $null }
    if ($count % 2 -eq 1) { return $sorted[[int](($count - 1) / 2)] }
    return ($sorted[$count / 2 - 1] + $sorted[$count / 2]) / 2.0
}

function Get-MetricSummary {
    param([double[]]$Values)
    $present = @($Values | Where-Object { $null -ne $_ })
    if ($present.Count -eq 0) {
        return [PSCustomObject]@{ Median = $null; Mean = $null; Min = $null; Max = $null; N = 0 }
    }
    $measure = $present | Measure-Object -Average -Minimum -Maximum
    return [PSCustomObject]@{
        Median = [math]::Round((Get-Median -Values $present), 1)
        Mean = [math]::Round($measure.Average, 1)
        Min = [int]$measure.Minimum
        Max = [int]$measure.Maximum
        N = $present.Count
    }
}

$metrics = @("TotalMs", "ProcessToMain", "MainEnter", "DiReady", "WindowComposed", "PreloadDone", "PreloadRootDone", "PreloadNoteDone", "WorkspaceComposed", "FirstNotePublished", "WindowFrameDrawn", "FirstContentDrawn")
$summaryLines = @()
$summaryLines += "Verse Windows startup benchmark"
$summaryLines += "Executable: $ExePath"
$summaryLines += "Label: $Label"
$summaryLines += "Warmup runs: $WarmupRuns"
$summaryLines += "Measured runs: $Runs"
$summaryLines += ""
$summaryLines += ("{0,-22} {1,8} {2,8} {3,8} {4,8} {5,4}" -f "Metric", "Median", "Mean", "Min", "Max", "N")
foreach ($metric in $metrics) {
    $values = @($records | ForEach-Object { $_.$metric } | Where-Object { $null -ne $_ } | ForEach-Object { [double]$_ })
    $summary = Get-MetricSummary -Values $values
    $summaryLines += ("{0,-22} {1,8} {2,8} {3,8} {4,8} {5,4}" -f $metric, $summary.Median, $summary.Mean, $summary.Min, $summary.Max, $summary.N)
}

$csvPath = Join-Path $OutputDir ("startup-benchmark-{0}.csv" -f $Label)
$summaryPath = Join-Path $OutputDir ("startup-benchmark-{0}-summary.txt" -f $Label)
$records | Select-Object Run, Warmup, TotalMs, WallMs, ProcessToMain, MainEnter, DiReady, WindowComposed, PreloadDone, PreloadRootDone, PreloadNoteDone, WorkspaceComposed, FirstNotePublished, WindowFrameDrawn, FirstContentDrawn, LogFile |
    Export-Csv -Path $csvPath -NoTypeInformation -Encoding UTF8
$summaryLines | Set-Content -Path $summaryPath -Encoding UTF8

Write-Host ""
$summaryLines | ForEach-Object { Write-Host $_ }
Write-Host ""
Write-Host "CSV: $csvPath"
Write-Host "Summary: $summaryPath"
