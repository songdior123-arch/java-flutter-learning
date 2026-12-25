@echo off
chcp 65001 >nul
title 启动 MySQL (3306)
echo ========================================
echo   启动 MySQL 8.0.29 (D:\workbuddy\tools)
echo ========================================
echo.

rem 检查是否已经在运行
netstat -ano | findstr ":3306 " | findstr LISTENING >nul
if %errorlevel%==0 (
    echo [提示] MySQL 已经在运行了（3306 端口已监听），无需重复启动。
    echo.
    timeout /t 3 >nul
    exit /b 0
)

echo 正在启动 MySQL，请勿关闭此窗口...
echo （关闭此窗口 = 停止 MySQL 服务）
echo.

"D:\workbuddy\tools\mysql-8.0.29-winx64\bin\mysqld.exe" --defaults-file=D:\workbuddy\tools\my.ini --console

echo.
echo [MySQL 已退出]
pause
