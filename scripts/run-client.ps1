param([switch]$Lan)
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

$main = Join-Path $projectRoot "bin\client\ClientMain.class"
if (!(Test-Path $main) -or (Get-ChildItem src -Recurse -Filter *.java |
        Where-Object { $_.LastWriteTime -gt (Get-Item $main).LastWriteTime } | Select-Object -First 1)) {
    & (Join-Path $PSScriptRoot "build.ps1")
}

$java = Find-Java
Write-Host "Starting Client using: $java"
$options = @()
if ($Lan) { $options += "--lan" }
& $java -cp "bin;lib/*" client.ClientMain @options
if ($LASTEXITCODE -ne 0) { throw "Khong mo duoc Client." }
