[CmdletBinding()]
param()

$ErrorActionPreference = "Continue"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$Stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$LogRoot = Join-Path $ProjectRoot "diagnostics"
$SessionDir = Join-Path $LogRoot $Stamp
New-Item -ItemType Directory -Force -Path $SessionDir | Out-Null

$Transcript = Join-Path $SessionDir "session-transcript.txt"
$GradleLog = Join-Path $SessionDir "gradle-check-build.log"
$ClientLog = Join-Path $SessionDir "test-instance-run.log"
$Summary = Join-Path $SessionDir "SUMMARY.txt"
$ExitCode = 0
$TestInstanceAttempted = $false

Start-Transcript -Path $Transcript -Force | Out-Null

function Write-Section([string]$Text) {
    Write-Host ""
    Write-Host ("=" * 72)
    Write-Host $Text
    Write-Host ("=" * 72)
}

try {
    Set-Location $ProjectRoot
    Write-Section "BladeCraft local diagnostic run"
    "Started: $(Get-Date -Format o)" | Set-Content $Summary
    "Project: $ProjectRoot" | Add-Content $Summary

    if (-not (Test-Path (Join-Path $ProjectRoot "gradlew.bat"))) {
        throw "gradlew.bat was not found. Extract these runner files into the BladeCraft project root, next to gradlew.bat."
    }

    Write-Section "Environment"
    "OS: $([System.Environment]::OSVersion.VersionString)" | Tee-Object -FilePath $Summary -Append
    "PowerShell: $($PSVersionTable.PSVersion)" | Tee-Object -FilePath $Summary -Append
    "JAVA_HOME: $env:JAVA_HOME" | Tee-Object -FilePath $Summary -Append
    where.exe java 2>&1 | Tee-Object -FilePath $Summary -Append
    java -version 2>&1 | Tee-Object -FilePath $Summary -Append

    $JavaVersionText = (java -version 2>&1 | Out-String)
    if ($JavaVersionText -notmatch 'version "?(21)([.+"]|$)') {
        Write-Warning "Java 21 was not positively detected. Gradle toolchain may still locate it, but the build can fail."
        "WARNING: Java 21 was not positively detected." | Add-Content $Summary
    }

    Write-Section "Gradle clean check build"
    Write-Host "This may download Gradle and dependencies on the first run."
    # Gradle test workers cannot load classes from a path with non-ASCII characters (Cyrillic),
    # so the build goes through the script that maps the project to a temporary drive letter.
    $BuildScript = Join-Path $ProjectRoot "tools\build-windows.ps1"
    & $BuildScript -GradleArguments @("--no-daemon", "--stacktrace", "clean", "check", "build") 2>&1 |
        Tee-Object -FilePath $GradleLog
    $GradleExit = $LASTEXITCODE
    "Gradle clean check build exit code: $GradleExit" | Tee-Object -FilePath $Summary -Append

    if ($GradleExit -ne 0) {
        $ExitCode = $GradleExit
        Write-Warning "Build/check failed. runClient will not be started."
    }
    else {
        Write-Section "Isolated production test instance (tools/test_instance.py)"
        Write-Host "This prepares a separate Minecraft 1.21.1 + Fabric 0.16.10 instance,"
        Write-Host "installs the freshly built production JAR, and launches it offline."
        Write-Host "It does not use your normal .minecraft folder or launcher profile."
        $Answer = Read-Host "Prepare and launch the isolated test instance now? (Y/N)"
        if ($Answer -match '^(Y|YES)$') {
            $PythonCommand = Get-Command py -ErrorAction SilentlyContinue
            $PythonPrefix = @()
            if ($PythonCommand) {
                $PythonExe = $PythonCommand.Source
                $PythonPrefix = @("-3")
            }
            else {
                $PythonCommand = Get-Command python -ErrorAction SilentlyContinue
                if ($PythonCommand) {
                    $PythonExe = $PythonCommand.Source
                }
                else {
                    throw "Python 3 was not found. Install Python 3 or add py.exe/python.exe to PATH."
                }
            }

            $TestInstanceScript = Join-Path $ProjectRoot "tools\\test_instance.py"
            if (-not (Test-Path $TestInstanceScript)) {
                throw "tools/test_instance.py was not found in the project."
            }

            $TestInstanceAttempted = $true
            $TestInstanceExit = 0
            foreach ($Action in @("prepare", "install", "launch")) {
                Write-Host ""
                Write-Host "Running test_instance.py $Action"
                if ($Action -eq "launch") {
                    & $PythonExe @PythonPrefix $TestInstanceScript $Action --no-build 2>&1 |
                        Tee-Object -FilePath $ClientLog -Append
                }
                else {
                    & $PythonExe @PythonPrefix $TestInstanceScript $Action 2>&1 |
                        Tee-Object -FilePath $ClientLog -Append
                }
                $ActionExit = $LASTEXITCODE
                "test_instance.py $Action exit code: $ActionExit" | Tee-Object -FilePath $Summary -Append
                if ($ActionExit -ne 0) {
                    $TestInstanceExit = $ActionExit
                    break
                }
            }
            if ($TestInstanceExit -ne 0) {
                $ExitCode = $TestInstanceExit
                Write-Warning "Isolated test-instance workflow failed. Review the Python output and instance logs."
            }
        }
        else {
            "test_instance.py workflow skipped by user." | Tee-Object -FilePath $Summary -Append
        }
    }
}
catch {
    $ExitCode = 1
    "SCRIPT ERROR: $_" | Tee-Object -FilePath $Summary -Append
    Write-Error $_
}
finally {
    Write-Section "Collecting diagnostics"
    try {
        $Candidates = @(
            (Join-Path $env:LOCALAPPDATA "BladeCraft\test-instance\logs\latest.log"),
            (Join-Path $env:LOCALAPPDATA "BladeCraft\test-instance\logs\debug.log")
        )
        foreach ($candidate in $Candidates) {
            if (Test-Path $candidate) {
                Copy-Item $candidate -Destination $SessionDir -Force
            }
        }

        $CrashDir = Join-Path $env:LOCALAPPDATA "BladeCraft\test-instance\crash-reports"
        if (Test-Path $CrashDir) {
            Get-ChildItem $CrashDir -File -Filter "*.txt" |
                Sort-Object LastWriteTime -Descending |
                Select-Object -First 3 |
                Copy-Item -Destination $SessionDir -Force
        }

        Get-ChildItem $ProjectRoot -File -Filter "hs_err_pid*.log" |
            Copy-Item -Destination $SessionDir -Force -ErrorAction SilentlyContinue

        $TestReport = Join-Path $ProjectRoot "build\reports\tests\test"
        if (Test-Path $TestReport) {
            Copy-Item $TestReport -Destination (Join-Path $SessionDir "test-report") -Recurse -Force
        }

        "test_instance.py workflow attempted: $TestInstanceAttempted" | Add-Content $Summary
        "Test instance path: $(Join-Path $env:LOCALAPPDATA 'BladeCraft\test-instance')" | Add-Content $Summary
        "Finished: $(Get-Date -Format o)" | Add-Content $Summary
        "Review files in: $SessionDir" | Add-Content $Summary
    }
    catch {
        "Diagnostic collection warning: $_" | Add-Content $Summary
    }

    Stop-Transcript | Out-Null

    $ZipPath = Join-Path $LogRoot "BladeCraft-Diagnostics-$Stamp.zip"
    try {
        Compress-Archive -Path (Join-Path $SessionDir "*") -DestinationPath $ZipPath -Force
        Write-Host ""
        Write-Host "Diagnostic archive created:"
        Write-Host $ZipPath
    }
    catch {
        Write-Warning "Could not create diagnostic ZIP: $_"
    }

    Write-Host ""
    Write-Host "Finished. Exit code: $ExitCode"
    Write-Host "Please send the BladeCraft-Diagnostics ZIP back here."
    Read-Host "Press Enter to close"
}

exit $ExitCode
