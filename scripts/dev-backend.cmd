@echo off
chcp 65001 >nul
setlocal
rem Start the backend (Spring Boot, port 8080)
cd /d "%~dp0..\zxyf-management"

where mvn >nul 2>nul
if errorlevel 1 goto :no_mvn

rem 端口 8080 已被占用时直接给出提示，避免 Maven 抛出长堆栈
powershell -NoProfile -Command "if (Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue) { exit 1 }"
if errorlevel 1 goto :port_busy

echo [dev-backend] 正在启动后端: http://127.0.0.1:8080
echo [dev-backend] 健康检查: GET http://127.0.0.1:8080/api/health（需登录后携带 token）
echo [dev-backend] 按 Ctrl+C 停止
call mvn spring-boot:run
exit /b %ERRORLEVEL%

:no_mvn
echo [dev-backend] 未找到 Maven（mvn），请确认已安装 Maven 3.9+ 并加入 PATH。
exit /b 1

:port_busy
echo [dev-backend] 端口 8080 已被占用，后端可能已在运行或存在残留进程。
echo [dev-backend] 查看占用进程:
echo     powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 8080 -State Listen | Select-Object LocalPort,OwningProcess"
echo [dev-backend] 关闭占用进程:
echo     powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 8080 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }"
exit /b 1