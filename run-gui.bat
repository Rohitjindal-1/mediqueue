@echo off
REM ============================================================
REM MediQueue V1.0 — Launch Swing GUI Mode
REM ============================================================

echo.
echo ========================================
echo   MediQueue V1.0 — Swing GUI Mode
echo ========================================
echo.

java -cp "out;lib\mysql-connector-j-8.0.33.jar" mediqueue.Main --gui

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo [NOTICE] Application terminated.
)

echo.
pause
