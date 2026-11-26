@echo off
REM ============================================================
REM MediQueue V1.0 - Compile Script
REM ============================================================

echo.
echo ========================================
echo   MediQueue V1.0 - Compiling...
echo ========================================
echo.

if exist out rmdir /s /q out
mkdir out

dir /s /b src\main\java\*.java > sources.txt
javac -Xlint:-this-escape -d out -cp "lib\mysql-connector-j-8.0.33.jar" @sources.txt

if %ERRORLEVEL% == 0 (
    echo.
    echo [SUCCESS] Compilation completed successfully!
    echo Output generated in the 'out' directory.
) else (
    echo.
    echo [ERROR] Compilation failed. Please review the errors above.
)

if exist sources.txt del sources.txt

echo.
pause
