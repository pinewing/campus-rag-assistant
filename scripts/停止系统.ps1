# 一键停止：结束占用 8080 与 5173 的进程
# 用法：pwsh -File .\scripts\停止系统.ps1

foreach ($port in 8080, 5173) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if (-not $conns) {
        Write-Host "端口 $port 未被占用"
        continue
    }
    $conns | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object {
        try {
            Stop-Process -Id $_ -Force -ErrorAction Stop
            Write-Host "已停止端口 $port 的进程 PID $_" -ForegroundColor Yellow
        } catch {
            Write-Host "停止 PID $_ 失败：$($_.Exception.Message)" -ForegroundColor Red
        }
    }
}
Write-Host "完成。" -ForegroundColor Green