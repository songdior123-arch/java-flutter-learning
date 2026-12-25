@echo off
chcp 65001 >nul
title 启动 Redis (6379)
echo ========================================
echo   启动 Redis 5.0.14.1 (D:\workbuddy\tools\redis)
echo ========================================
echo.

rem 检查是否已经在运行
netstat -ano | findstr ":6379 " | findstr LISTENING >nul
if %errorlevel%==0 (
    echo [提示] Redis 已经在运行了（6379 端口已监听），无需重复启动。
    echo.
    timeout /t 3 >nul
    exit /b 0
)

echo 正在启动 Redis，请勿关闭此窗口...
echo （关闭此窗口 = 停止 Redis 服务）
echo.

cd /d D:\workbuddy\tools\redis
redis-server.exe redis.windows.conf

echo.
echo [Redis 已退出]
pause
