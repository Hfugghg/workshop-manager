@echo off
chcp 65001 >nul
cd /d "%~dp0"
if not defined JAVA_HOME (
    echo ERROR: Set JAVA_HOME to a JDK 25 installation.
    exit /b 1
)
if not exist "%JAVA_HOME%\bin\java.exe" (
    echo ERROR: JAVA_HOME does not point to a JDK installation.
    exit /b 1
)
"%JAVA_HOME%\bin\java.exe" -XshowSettings:properties -version 2>&1 | findstr /r /c:"^[ ]*java\.specification\.version = 25$" >nul
if errorlevel 1 (
    echo ERROR: JAVA_HOME must point to JDK 25.
    exit /b 1
)
set "PROXY_ARGS="
if defined WM_PROXY set "PROXY_ARGS=--proxy %WM_PROXY%"
"%JAVA_HOME%\bin\java.exe" -Dfile.encoding=UTF-8 -cp "target\classes;target\lib\*" probe.JavaSteamProbe %PROXY_ARGS% %*
set RC=%ERRORLEVEL%
echo.
echo ==== JavaSteamProbe exited with code %RC% ====
pause
