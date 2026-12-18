@echo off
setlocal
if exist "%~dp0dist\AcademicPlannerBuddy.jar" (
    java -jar "%~dp0dist\AcademicPlannerBuddy.jar"
) else (
    echo Build dist\AcademicPlannerBuddy.jar first using: ant jar
    exit /b 1
)
