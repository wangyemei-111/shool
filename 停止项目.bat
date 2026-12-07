@echo off
setlocal
title 停止学生评教系统
cd /d "%~dp0"
echo ==========================================
echo   停止“学生评教系统”（占用 8080 端口）
echo ==========================================
echo.

echo [1/3] 结束占用 8080 端口的进程...
powershell -NoProfile -ExecutionPolicy Bypass -Command "Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | Select-Object -ExpandProperty OwningProcess -Unique | ForEach-Object { try { Stop-Process -Id $_ -Force -ErrorAction Stop; Write-Host ('    已结束进程 PID ' + $_) } catch { Write-Host ('    结束失败 PID ' + $_ + ' : ' + $_.Exception.Message) } }"

echo [2/3] 结束残留的 student-eval 进程...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$p = Get-CimInstance Win32_Process | Where-Object { $_.Name -eq 'java.exe' -and $_.CommandLine -like '*student-eval*' }; if ($p) { $p | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue; Write-Host ('    已结束 java PID ' + $_.ProcessId) } } else { Write-Host '    没有残留进程' }"

echo [3/3] 检查端口状态...
powershell -NoProfile -ExecutionPolicy Bypass -Command "Start-Sleep -Milliseconds 900; if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { Write-Host '    [失败] 8080 仍被占用，可能是 IDEA 里还在运行，请先点 IDEA 的停止按钮' } else { Write-Host '    [成功] 8080 已释放，服务已停止' }"

echo.
echo 说明：本脚本只停 Web 服务，MySQL 仍保持运行。
echo.
pause