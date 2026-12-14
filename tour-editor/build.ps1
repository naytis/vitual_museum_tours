param([string]$Jdk = $env:JAVA_HOME, [switch]$Test)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if ($Jdk) {
    $env:JAVA_HOME = $Jdk
    $env:Path = "$Jdk\bin;$env:Path"
}
if ($Test) {
    & mvn test
} else {
    & ..\start.bat
}
if ($LASTEXITCODE -ne 0) { throw 'Ошибка сборки или запуска' }
