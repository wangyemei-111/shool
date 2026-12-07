@echo off
setlocal
title 启动学生评教系统
cd /d "%~dp0"
set "APP_DIR=%~dp0"
if "%APP_DIR:~-1%"=="\" set "APP_DIR=%APP_DIR:~0,-1%"
set "JAVA_EXE=E:\dev\jdk17\bin\java.exe"
set "JAR=%APP_DIR%\target\student-eval-1.0.0.jar"

echo ==========================================
echo   启动“学生评教系统”
echo   运行目录：%APP_DIR%
echo ==========================================
echo.

if not exist "%JAVA_EXE%" (
  echo [错误] 找不到 JDK：%JAVA_EXE%
  echo        请确认 E:\dev\jdk17 是否存在。
  echo.
  pause
  exit /b 1
)
if not exist "%JAR%" (
  echo [错误] 找不到 jar：%JAR%
  echo        请先在项目目录打包：mvn -DskipTests clean package
  echo.
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { exit 1 }"
if errorlevel 1 (
  echo [提示] 8080 端口已有程序在运行，可能是 IDEA 里已经跑着项目，
  echo        或上次没有执行“停止项目.bat”。为避免端口冲突，本次不重复启动。
  echo.
  pause
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "if (Get-NetTCPConnection -LocalPort 3306 -State Listen -ErrorAction SilentlyContinue) { exit 0 } else { exit 1 }"
if errorlevel 1 (
  echo [警告] 3306 端口没有监听，MySQL 可能没有启动，登录会失败。
  echo        启动 MySQL：E:\dev\mysql\bin\mysqld.exe --defaults-file=E:\dev\mysql\my.ini
  echo.
)

echo [1/2] 后台启动服务...
if not exist "%APP_DIR%\logs" mkdir "%APP_DIR%\logs"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Start-Process -FilePath '%JAVA_EXE%' -ArgumentList '-Dfile.encoding=UTF-8','-jar','%JAR%' -WorkingDirectory '%APP_DIR%' -RedirectStandardOutput '%APP_DIR%\logs\console.log' -RedirectStandardError '%APP_DIR%\logs\console.err' -WindowStyle Hidden"

echo [2/2] 等待服务就绪，最多 40 秒...
set TRIES=0
:waitloop
set /a TRIES+=1
powershell -NoProfile -ExecutionPolicy Bypass -Command "try { $r = Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/ping' -UseBasicParsing -TimeoutSec 2; if ($r.StatusCode -eq 200) { exit 0 } } catch {}; exit 1" >nul 2>&1
if not errorlevel 1 goto ready
if %TRIES% GEQ 40 goto failed
ping -n 2 127.0.0.1 >nul
goto waitloop

:ready
echo.
echo [成功] 服务已启动
echo   电脑：http://localhost:8080
set "LOCALIP="
for /f "tokens=2 delims=:" %%i in ('ipconfig ^| findstr /c:"IPv4"') do (
  if not defined LOCALIP set "LOCALIP=%%i"
)
set "LOCALIP=%LOCALIP: =%"
if defined LOCALIP echo   手机：http://%LOCALIP%:8080  ^(同一 Wi-Fi 下^)
echo.
echo 日志：%APP_DIR%\logs\console.log
echo 停止：双击“停止项目.bat”，或在 IDEA 里点停止按钮
echo.
pause
exit /b 0

:failed
echo.
echo [失败] 40 秒内没有等到服务就绪，请查看日志：
echo        %APP_DIR%\logs\console.log
echo        %APP_DIR%\logs\console.err
echo.
pause
exit /b 1