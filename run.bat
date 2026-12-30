@echo off
setlocal
cd /d "%~dp0"
if not exist "build\classes" mkdir "build\classes"
dir /s /b "src\*.java" > "build\sources.txt"
javac --release 17 -encoding UTF-8 -d "build\classes" @"build\sources.txt"
if errorlevel 1 (
    echo Compilation failed. Ensure JDK 17 or newer is installed and on PATH.
    exit /b 1
)
java -cp "build\classes" com.academicplanner.Main
