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
$verseProcess = Start-Process -FilePath $exePath -PassThru

$deadline = (Get-Date).AddSeconds(15)
while ((Get-Date) -lt $deadline) {
    $verseProcess.Refresh()
    if ($verseProcess.HasExited) {
        Write-Error "Verse exited before its window appeared"
        exit 1
    }
    if ($verseProcess.MainWindowHandle -ne [IntPtr]::Zero) {
        break
    }
    Start-Sleep -Milliseconds 100
}

if ($verseProcess.MainWindowHandle -eq [IntPtr]::Zero) {
    Write-Warning "Verse is running, but its window did not appear in time to be focused."
    exit 0
}

Add-Type -TypeDefinition @"
using System;
using System.Runtime.InteropServices;

public static class VerseWindowFocus
{
    private const int SW_RESTORE = 9;
    private const byte VK_MENU = 0x12;
    private const uint KEYEVENTF_KEYUP = 0x2;

    [DllImport("user32.dll")]
    private static extern bool ShowWindowAsync(IntPtr hWnd, int nCmdShow);

    [DllImport("user32.dll")]
    private static extern bool SetForegroundWindow(IntPtr hWnd);

    [DllImport("user32.dll")]
    private static extern bool BringWindowToTop(IntPtr hWnd);

    [DllImport("user32.dll")]
    private static extern bool IsIconic(IntPtr hWnd);

    [DllImport("user32.dll")]
    private static extern IntPtr GetForegroundWindow();

    [DllImport("user32.dll")]
    private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);

    [DllImport("kernel32.dll")]
    private static extern uint GetCurrentThreadId();

    [DllImport("user32.dll")]
    private static extern bool AttachThreadInput(uint idAttach, uint idAttachTo, bool fAttach);

    [DllImport("user32.dll")]
    private static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);

    public static void Focus(IntPtr hWnd)
    {
        if (hWnd == IntPtr.Zero)
        {
            return;
        }

        if (IsIconic(hWnd))
        {
            ShowWindowAsync(hWnd, SW_RESTORE);
        }

        IntPtr foreground = GetForegroundWindow();
        uint foregroundProcessId;
        uint foregroundThread = GetWindowThreadProcessId(foreground, out foregroundProcessId);
        uint currentThread = GetCurrentThreadId();
        bool attached = foregroundThread != 0
            && foregroundThread != currentThread
            && AttachThreadInput(currentThread, foregroundThread, true);

        try
        {
            keybd_event(VK_MENU, 0, 0, UIntPtr.Zero);
            keybd_event(VK_MENU, 0, KEYEVENTF_KEYUP, UIntPtr.Zero);
            BringWindowToTop(hWnd);
            SetForegroundWindow(hWnd);
        }
        finally
        {
            if (attached)
            {
                AttachThreadInput(currentThread, foregroundThread, false);
            }
        }
    }
}
"@

[VerseWindowFocus]::Focus($verseProcess.MainWindowHandle)
