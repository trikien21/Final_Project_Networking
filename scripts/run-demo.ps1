# MySQL rieng cho bai tap, chi chay tren may nay.
param([switch]$OpenClient, [switch]$Lan)
$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)
$mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin"
$dir = Join-Path $PWD ".demo"
$data = Join-Path $dir "data"
$config = Join-Path $dir "server.properties"
$firstRun = !(Test-Path $dir)
if ($Lan) {
    # Chi mo Server tren dia chi Wi-Fi. Khong sua file cau hinh cua che do mot may.
    $wifi = [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
        Where-Object { $_.OperationalStatus -eq 'Up' -and $_.NetworkInterfaceType -eq 'Wireless80211' } |
        Sort-Object { $_.GetIPProperties().GatewayAddresses.Count } -Descending
    $lanIP = $wifi | ForEach-Object { $_.GetIPProperties().UnicastAddresses } |
        Where-Object { $_.Address.AddressFamily -eq 'InterNetwork' -and $_.Address.IPAddressToString -notlike '169.254.*' } |
        Select-Object -First 1 -ExpandProperty Address
    if (!$lanIP) { throw "Khong tim thay IPv4 Wi-Fi. Hay ket noi Wi-Fi va mo lai Server." }
}
if (!(Test-Path "$mysql\mysqld.exe")) { throw "Khong tim thay MySQL Server 8.0." }
if (netstat -ano -p tcp | Select-String ':(3307|5050)\s+.*LISTENING') {
    throw "Cong 3307 hoac 5050 dang ban. Neu demo da chay, mo scripts\run-client.ps1."
}
& "$PSScriptRoot\build.ps1"

$options = @("--no-defaults", "--no-monitor", "--datadir=`"$data`"", "--port=3307", "--bind-address=127.0.0.1", "--mysqlx=OFF")
if ($firstRun) {
    New-Item -ItemType Directory -Path $dir | Out-Null
    & "$mysql\mysqld.exe" --no-defaults --initialize-insecure "--datadir=$data"
    if ($LASTEXITCODE -ne 0) { throw "Khong tao duoc MySQL demo." }
    $password = [guid]::NewGuid().ToString("N")
    $init = Join-Path $dir "first.sql"
    "ALTER USER 'root'@'localhost' IDENTIFIED BY '$password';" | Set-Content $init -Encoding ASCII
    $options += "--init-file=`"$init`""
} elseif (!(Test-Path $config)) {
    throw "Thieu .demo/server.properties. Kiem tra thu muc .demo, khong tu dong ghi de."
}

$db = Start-Process "$mysql\mysqld.exe" -ArgumentList $options -WindowStyle Hidden -PassThru
try {
    for ($i = 0; $i -lt 60; $i++) {
        if ($db.HasExited) { throw "MySQL demo da dung. Xem file .err trong .demo/data." }
        $listener = netstat -ano -p tcp | Select-String (':3307\s+.*LISTENING\s+' + $db.Id + '\s*$')
        if ($listener) { break }
        Start-Sleep -Milliseconds 500
    }
    if (!$listener) { throw "MySQL demo chua san sang." }
    if ($firstRun) {
        $env:MYSQL_PWD = $password
        try {
            foreach ($file in "database/schema.sql", "database/seed.sql") {
                Get-Content $file -Raw -Encoding UTF8 | & "$mysql\mysql.exe" --no-defaults -h 127.0.0.1 -P 3307 -u root --default-character-set=utf8mb4
                if ($LASTEXITCODE -ne 0) { throw "Loi tao du lieu mau: $file" }
            }
        } finally { Remove-Item Env:MYSQL_PWD }
        @("server.host=127.0.0.1", "server.port=5050",
          "db.url=jdbc:mysql://127.0.0.1:3307/rental_management?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8",
          "db.username=root", "db.password=$password") | Set-Content $config -Encoding ASCII
        Remove-Item -LiteralPath $init
    }
    if ($OpenClient) {
        # Oracle javapath co the mo java.exe con. Chay truc tiep de lay dung PID.
        $javaHome = & {
            $ErrorActionPreference = "Continue"
            java -XshowSettings:properties -version 2>&1 | ForEach-Object {
                if ("$_" -match '^\s*java\.home = (.+)$') { $Matches[1].Trim() }
            }
        }
        $server = Start-Process "$javaHome\bin\java.exe" -ArgumentList '-cp "bin;lib/*" server.ServerMain .demo/server.properties' -NoNewWindow -PassThru
        try {
            for ($i = 0; $i -lt 40; $i++) {
                if ($server.HasExited) { throw "Server khong khoi dong duoc." }
                $ready = netstat -ano -p tcp | Select-String (':5050\s+.*LISTENING\s+' + $server.Id + '\s*$')
                if ($ready) { break }
                Start-Sleep -Milliseconds 500
            }
            if (!$ready) { throw "Server chua san sang." }
            & "$PSScriptRoot\run-client.ps1"
        } finally {
            if (!$server.HasExited) { Stop-Process -InputObject $server }
        }
    } elseif ($Lan) {
        Write-Host "IP NHAP TREN MAY CLIENT: $lanIP" -ForegroundColor Green
        Write-Host "Giu cua so nay mo. Nhan Ctrl+C de dung Server."
        & "$PSScriptRoot\run-server.ps1" -ConfigPath $config -BindAddress $lanIP.IPAddressToString
    } else {
        & "$PSScriptRoot\run-server.ps1" -ConfigPath $config
    }
} finally {
    if (!$db.HasExited -and (Test-Path $config)) {
        $env:MYSQL_PWD = (Get-Content $config | Where-Object { $_ -like 'db.password=*' }).Substring(12)
        try { & "$mysql\mysqladmin.exe" --no-defaults -h 127.0.0.1 -P 3307 -u root shutdown }
        finally { Remove-Item Env:MYSQL_PWD }
    }
}
