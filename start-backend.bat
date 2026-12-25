@echo off
chcp 65001 >nul
title 启动后端 (8080)
echo ========================================
echo   启动 Spring Boot 后端 (8080)
echo ========================================
echo.

rem 1. 检查 MySQL 是否在运行，没跑就先提示
netstat -ano | findstr ":3306 " | findstr LISTENING >nul
if not %errorlevel%==0 (
    echo [错误] MySQL 没有运行！后端连不上数据库会启动失败。
    echo.
    echo 请先双击运行: start-mysql.bat
    echo.
    pause
    exit /b 1
)
echo [OK] MySQL 运行中

rem 1.5 检查 Redis 是否在运行（飘窗功能依赖它）
netstat -ano | findstr ":6379 " | findstr LISTENING >nul
if not %errorlevel%==0 (
    echo [警告] Redis 没有运行！后端能启动，但飘窗接口会报错。
    echo        如需使用飘窗功能，请另外双击运行: start-redis.bat
    echo.
) else (
    echo [OK] Redis 运行中
)

rem 2. 检查 jar 是否存在
if not exist "D:\workbuddy\2026-12-17-18-12-27\backend\target\backend-1.0.0.jar" (
    echo [错误] 找不到 jar 文件，请先编译：
    echo   cd backend ^&^& mvn package -DskipTests
    echo.
    pause
    exit /b 1
)
echo [OK] jar 文件存在

rem 3. 检查 8080 是否被占用
netstat -ano | findstr ":8080 " | findstr LISTENING >nul
if %errorlevel%==0 (
    echo [警告] 8080 端口已被占用，可能有旧的后端还在跑。
    echo 如果需要，先执行：taskkill /F /PID ^^<PID^^>
    echo.
)

echo.
echo 正在启动后端，看到 "Started BackendApplication" 即成功...
echo （关闭此窗口 = 停止后端服务）
echo.

cd /d D:\workbuddy\2026-12-17-18-12-27\backend
java -jar target\backend-1.0.0.jar

echo.
echo [后端已退出]
pause
