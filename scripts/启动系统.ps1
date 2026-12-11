# 一键启动：后端(8080) + 前端(5173)，独立进程，关掉这个窗口也不会停
# 用法：右键“使用 PowerShell 运行”，或在 PowerShell 里执行 pwsh -File .\scripts\启动系统.ps1

$root = Split-Path -Parent $PSScriptRoot
$be = Join-Path $root "rag-assistant-backend"
$fe = Join-Path $root "rag-assistant-frontend"
$jar = Join-Path $be "target\rag-assistant-backend-1.0.0.jar"
$java = "C:\Program Files\Java\jdk-11\bin\java.exe"
$npm = "C:\Users\HP\AppData\Local\Doubao\User Data\sandbox_runtime\bases\ca52cca8393ceb2a8741a52854fa7fa0\node\npm.cmd"

function Test-Port($port) {
    return [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

if (-not (Test-Path $jar)) {
    Write-Host "找不到后端 jar，请先打包：mvn -DskipTests package" -ForegroundColor Yellow
    exit 1
}

if (Test-Port 8080) {
    Write-Host "后端已在运行 (8080)" -ForegroundColor Green
} else {
    Write-Host "启动后端 (8080) ..."
    Start-Process -FilePath "cmd.exe" `
        -ArgumentList "/c start `"`" /min `"$java`" -jar `"$jar`"" `
        -WorkingDirectory $be -WindowStyle Hidden
}

if (Test-Port 5173) {
    Write-Host "前端已在运行 (5173)" -ForegroundColor Green
} else {
    Write-Host "启动前端 (5173) ..."
    Start-Process -FilePath "cmd.exe" `
        -ArgumentList "/c start `"`" /min cmd /c `"`"$npm`" run dev > vite.log 2>&1`"" `
        -WorkingDirectory $fe -WindowStyle Hidden
}

Write-Host "等待服务就绪（约 25 秒）..." -ForegroundColor Cyan
for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Seconds 1
    if ((Test-Port 8080) -and (Test-Port 5173)) { break }
}

$okBe = Test-Port 8080
$okFe = Test-Port 5173
Write-Host ("后端 8080：" + $(if ($okBe) { "已就绪" } else { "未就绪，看 backend.log" }))
Write-Host ("前端 5173：" + $(if ($okFe) { "已就绪" } else { "未就绪，看 vite.log" }))

if ($okFe) {
    Start-Process "http://localhost:5173/"
    Write-Host ""
    Write-Host "已打开 http://localhost:5173/" -ForegroundColor Green
    Write-Host "学生端 stu01/123456 · 教师端 tea01/123456 · 后台管理端 admin/123456"
}