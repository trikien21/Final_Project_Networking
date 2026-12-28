$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

function Find-JavaTool([string]$toolName) {
    $cmd = Get-Command $toolName -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }
    $candidates = @()
    if ($env:JAVA_HOME) {
        $candidates += Join-Path $env:JAVA_HOME "bin\$toolName.exe"
    }
    $candidates += "C:\Program Files\Android\Android Studio\jbr\bin\$toolName.exe"
    $searchRoots = @("C:\Program Files\Java", "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Microsoft", "$env:USERPROFILE\.jdks")
    foreach ($root in $searchRoots) {
        if (Test-Path $root) {
            $found = Get-ChildItem -Path $root -Depth 2 -Filter "$toolName.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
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
    throw "Khong tim thay $toolName. Hay cai dat JDK hoac them JAVA_HOME/bin vao PATH."
}

$javac = Find-JavaTool "javac"
Write-Host "Using javac: $javac"

$binDir = Join-Path $projectRoot "bin"
if (Test-Path $binDir) {
    Remove-Item -Recurse -Force $binDir
}
New-Item -ItemType Directory -Path $binDir | Out-Null

# Duong dan tuong doi de thu muc giai nen co the chua ten tieng Viet.
$sources = Get-ChildItem -Path (Join-Path $projectRoot "src") -Recurse -Filter "*.java" |
    ForEach-Object { $_.FullName.Substring($projectRoot.Length + 1) }
Write-Host "Compiling $($sources.Count) Java files..."

$argFile = Join-Path $binDir "sources.txt"
$sources | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content -Path $argFile -Encoding ASCII

& $javac -encoding UTF-8 -cp "lib/*" -d $binDir "@$argFile"
$exitCode = $LASTEXITCODE
Remove-Item -Force $argFile -ErrorAction SilentlyContinue

if ($exitCode -ne 0) {
    throw "Bien dich that bai (exit code $exitCode)."
}

Write-Host "Build thanh cong! Output: $binDir"
