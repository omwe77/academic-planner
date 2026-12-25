@echo off
setlocal
if exist "%~dp0dist\AcademicPlanner.jar" (
    java -jar "%~dp0dist\AcademicPlanner.jar"
) else (
    echo Build dist\AcademicPlanner.jar first using: ant jar
    exit /b 1
)
