param([Parameter(ValueFromRemainingArguments = $true)][string[]]$GradleArguments)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$drive = $null
try {
    if ($root -match '[^\x00-\x7F]') {
        $used = [System.IO.Directory]::GetLogicalDrives()
        foreach ($letter in 'B','D','E','F','G','H','I','J','K','L','M','N','O','P','Q','R','S','T','U','V','W','X','Y','Z') {
            if ($used -contains "${letter}:\") { continue }
            & subst "${letter}:" $root
            # A letter can be taken without being listed: then try the next one.
            if ($LASTEXITCODE -eq 0) {
                $drive = "${letter}:"
                break
            }
        }
        if (!$drive) { throw 'No free drive letter for Gradle' }
        Push-Location "$drive\"
    } else {
        Push-Location $root
    }
    try {
        if (!$GradleArguments) { $GradleArguments = @('clean', 'build', 'test') }
        # Gradle writes warnings to stderr. When a caller redirects it, 'Stop' would abort the build.
        $ErrorActionPreference = 'Continue'
        Write-Host "Gradle runs in $((Get-Location).Path)"
        & .\gradlew.bat @GradleArguments
        $result = $LASTEXITCODE
    } finally { Pop-Location }
} finally {
    if ($drive) { & subst $drive /D }
}
exit $result
