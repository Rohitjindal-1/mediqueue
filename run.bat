@echo off
REM ============================================================
REM MediQueue V1.0 — Launch Terminal CLI Mode (Default)
REM ============================================================

echo.
echo ========================================
echo   MediQueue V1.0 — Terminal CLI Mode
echo ========================================
echo.

java -cp "out;lib\mysql-connector-j-8.0.33.jar" mediqueue.Main

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo [NOTICE] Application terminated.
)

echo.
pause
