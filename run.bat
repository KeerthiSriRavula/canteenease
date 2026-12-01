@echo off
setlocal
cd /d "%~dp0"

set "CATALINA_HOME=%~dp0.tools\apache-tomcat-10.1.62"
set "CATALINA_BASE=%~dp0.tools\apache-tomcat-10.1.62"

echo [1/3] Building CanteenEase WAR with Maven...
call .\.tools\apache-maven-3.9.16\bin\mvn.cmd package -DskipTests
if errorlevel 1 (
    echo Build failed.
    pause
    exit /b 1
)

echo [2/3] Deploying WAR to Apache Tomcat 10.1 (Port 8082)...
call "%CATALINA_HOME%\bin\shutdown.bat" >nul 2>&1
timeout /t 2 /nobreak >nul
copy /Y "target\canteenease.war" "%CATALINA_HOME%\webapps\canteenease.war" >nul

echo [3/3] Starting Tomcat on http://localhost:8082/canteenease/ ...
call "%CATALINA_HOME%\bin\startup.bat"

echo.
echo CanteenEase is starting! Open in browser: http://localhost:8082/canteenease/
echo Staff Login: staff@canteenease.edu / Staff@123
echo To stop Tomcat later, run stop.bat
pause
