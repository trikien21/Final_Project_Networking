param(
    [switch]$SeedOnly,
    [string]$ConfigPath = "config/server.properties"
)

$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

function Find-MySql() {
    $cmd = Get-Command mysql -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }
    $candidates = @(
        "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe",
        "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe",
        "C:\xampp\mysql\bin\mysql.exe",
        "C:\laragon\bin\mysql\mysql-8.0.30-winx64\bin\mysql.exe"
    )
    foreach ($c in $candidates) {
        if (Test-Path $c) {
            return $c
        }
    }
    throw "Khong tim thay mysql.exe. Hay cai dat MySQL Server 8+ hoac them thu muc bin vao PATH."
}

function Read-Properties([string]$path) {
    $map = @{}
    if (-not (Test-Path $path)) {
        throw "Khong tim thay file cau hinh: $path (hay copy tu config/server.properties.example)."
    }
    foreach ($rawLine in Get-Content -Path $path -Encoding UTF8) {
        $line = $rawLine.Trim()
        if ($line -eq "" -or $line.StartsWith("#") -or $line.StartsWith("!")) {
            continue
        }
        $idx = $line.IndexOf("=")
        if ($idx -gt 0) {
            $key = $line.Substring(0, $idx).Trim()
            $val = $line.Substring($idx + 1)
            $map[$key] = $val
        }
    }
    return $map
}

$props = Read-Properties $ConfigPath
$dbUrl = if ($props.ContainsKey("db.url")) { $props["db.url"].Trim() } else { "" }
$dbHost = "127.0.0.1"
$dbPort = "3306"
if ($dbUrl -match "jdbc:mysql://([^:/?]+)(?::(\d+))?") {
    $dbHost = $Matches[1]
    if ($Matches[2]) {
        $dbPort = $Matches[2]
    }
}
$dbUser = if ($props.ContainsKey("db.username") -and $props["db.username"].Trim() -ne "") { $props["db.username"].Trim() } else { "root" }
$dbPass = if ($props.ContainsKey("db.password")) { $props["db.password"] } else { "" }

$mysql = Find-MySql
Write-Host "Using mysql: $mysql"
Write-Host "Target: ${dbUser}@${dbHost}:${dbPort}"

$prevPwd = $env:MYSQL_PWD
try {
    if ($dbPass -ne "") {
        $env:MYSQL_PWD = $dbPass
    } else {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }

    if (-not $SeedOnly) {
        Write-Host "Importing database/schema.sql..."
        $schemaSql = Get-Content -Path (Join-Path $projectRoot "database\schema.sql") -Raw -Encoding UTF8
        $schemaSql | & $mysql --default-character-set=utf8mb4 -h $dbHost -P $dbPort -u $dbUser
        if ($LASTEXITCODE -ne 0) {
            throw "Import schema.sql that bai (exit code $LASTEXITCODE)."
        }
    }

    Write-Host "Importing database/seed.sql..."
    $seedSql = Get-Content -Path (Join-Path $projectRoot "database\seed.sql") -Raw -Encoding UTF8
    $seedSql | & $mysql --default-character-set=utf8mb4 -h $dbHost -P $dbPort -u $dbUser
    if ($LASTEXITCODE -ne 0) {
        throw "Import seed.sql that bai (exit code $LASTEXITCODE)."
    }

    Write-Host "Kiem tra danh sach bang va so luong ban ghi..."
    $verifySql = @"
USE rental_management;
SELECT table_name, table_rows
FROM information_schema.tables
WHERE table_schema = 'rental_management'
ORDER BY table_name;
SELECT 'tenants' AS tbl, COUNT(*) AS cnt FROM tenants
UNION ALL SELECT 'users', COUNT(*) FROM users
UNION ALL SELECT 'rooms', COUNT(*) FROM rooms
UNION ALL SELECT 'contracts', COUNT(*) FROM contracts
UNION ALL SELECT 'utility_rates', COUNT(*) FROM utility_rates
UNION ALL SELECT 'utility_meters', COUNT(*) FROM utility_meters
UNION ALL SELECT 'utility_readings', COUNT(*) FROM utility_readings
UNION ALL SELECT 'invoices', COUNT(*) FROM invoices
UNION ALL SELECT 'invoice_details', COUNT(*) FROM invoice_details
UNION ALL SELECT 'payments', COUNT(*) FROM payments
UNION ALL SELECT 'notifications', COUNT(*) FROM notifications;
"@
    $verifySql | & $mysql --default-character-set=utf8mb4 -h $dbHost -P $dbPort -u $dbUser -t
    if ($LASTEXITCODE -ne 0) {
        throw "Kiem tra du lieu sau import that bai (exit code $LASTEXITCODE)."
    }

    Write-Host "Khoi tao database thanh cong!"
} finally {
    if ($null -ne $prevPwd) {
        $env:MYSQL_PWD = $prevPwd
    } else {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}
