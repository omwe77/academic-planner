@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"
if not exist "build\classes" mkdir "build\classes"
type nul > "build\sources.txt"
for /r "src" %%f in (*.java) do (
    set "p=%%~f"
    set "p=!p:\=/!"
    >> "build\sources.txt" echo "!p!"
)
javac --release 17 -encoding UTF-8 -d "build\classes" @"build\sources.txt"
if errorlevel 1 (
    echo Compilation failed. Ensure JDK 17 or newer is installed and on PATH.
    exit /b 1
)
java -cp "build\classes" com.academicplanner.Main
