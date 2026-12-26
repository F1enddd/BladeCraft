param([Parameter(ValueFromRemainingArguments = $true)][string[]]$GradleArguments)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$drive = $null
try {
    if ($root -match '[^\x00-\x7F]') {
        foreach ($letter in 'B','C','D','E','F','G','H','I','J','K','L','M','N','O','P','Q','R','S','T','U','V','W','X','Y','Z') {
            if (!(Test-Path "${letter}:\\")) {
                & subst "${letter}:" $root
                if ($LASTEXITCODE -ne 0) { throw 'Cannot map temporary build drive' }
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
        & .\gradlew.bat @GradleArguments
        $result = $LASTEXITCODE
    } finally { Pop-Location }
} finally {
    if ($drive) { & subst $drive /D }
}
exit $result
