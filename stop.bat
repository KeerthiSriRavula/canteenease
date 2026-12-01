@echo off
setlocal
cd /d "%~dp0"
set "CATALINA_HOME=%~dp0.tools\apache-tomcat-10.1.62"
set "CATALINA_BASE=%~dp0.tools\apache-tomcat-10.1.62"
call "%CATALINA_HOME%\bin\shutdown.bat"
echo Tomcat shutdown requested.
