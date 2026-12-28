param(
    [string]$ConfigPath = "config/server.properties",
    [string]$BindAddress
)

$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

function Find-Java() {
    $cmd = Get-Command java -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }
    $candidates = @()
    if ($env:JAVA_HOME) {
        $candidates += Join-Path $env:JAVA_HOME "bin\java.exe"
    }
    $candidates += "C:\Program Files\Android\Android Studio\jbr\bin\java.exe"
    $searchRoots = @("C:\Program Files\Java", "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Microsoft", "$env:USERPROFILE\.jdks")
    foreach ($root in $searchRoots) {
        if (Test-Path $root) {
            $found = Get-ChildItem -Path $root -Depth 2 -Filter "java.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
            if ($found) {
                $candidates += $found.FullName
            }
        }
    }
    foreach ($c in $candidates) {
        if (Test-Path $c) {
            return $c
        }
    }
    throw "Khong tim thay java. Hay cai dat JDK hoac them JAVA_HOME/bin vao PATH."
}

if (-not (Test-Path (Join-Path $projectRoot "bin\server\ServerMain.class"))) {
    & (Join-Path $PSScriptRoot "build.ps1")
}

$java = Find-Java
Write-Host "Starting Server using: $java"
$options = @()
if ($BindAddress) { $options += "-Dserver.host=$BindAddress" }
& $java @options -cp "bin;lib/*" server.ServerMain $ConfigPath
if ($LASTEXITCODE -ne 0) { throw "Server da dung. Kiem tra loi o tren." }
