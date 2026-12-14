@echo off
rem ===========================================================================
rem  run-demo.bat - SpeakMate / YuBan AI one-click launcher
rem    1) stop an old instance on port 8080 (so you never see a stale page)
rem    2) rebuild jar if src/ is newer than the jar (maven from IntelliJ)
rem    3) start redis if present (optional, app degrades gracefully)
rem    4) start Spring Boot, wait for port 8080, open browser (cache-busted URL)
rem  Keep this file pure ASCII: cmd.exe mis-parses UTF-8 Chinese comments.
rem ===========================================================================
setlocal enabledelayedexpansion
cd /d "%~dp0"

set "JAVA=C:\Program Files\Java\jdk-17\bin\java.exe"
set "MVN=D:\Program Files\JetBrains\IntelliJ IDEA 2022.3\plugins\maven\lib\maven3\bin\mvn.cmd"
set "REDIS_HOME=D:\CSDN\tools\redis"
set "JAR=target\speakmate-1.0.0.jar"

echo ============================================
echo   YuBan AI (SpeakMate) launcher
echo   project : %~dp0
echo ============================================

if not exist "%JAVA%" (
  echo [ERROR] JDK 17 not found: %JAVA%
  echo Edit the JAVA= line in this bat.
  pause
  exit /b 1
)

rem ---------- 0) kill old instance on 8080 --------------------------------
powershell -NoProfile -Command "$c = Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue; if ($c) { $c | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }; Start-Sleep -Seconds 1; Write-Host '       old instance on 8080 stopped.' } else { Write-Host '       port 8080 is free.' }"

rem ---------- 1) build if needed -------------------------------------------
set "NEED_BUILD=0"
if not exist "%JAR%" set "NEED_BUILD=1"
if "%NEED_BUILD%"=="0" (
  powershell -NoProfile -Command "if ((Get-ChildItem -Recurse 'src\main' | Sort-Object LastWriteTime -Descending | Select-Object -First 1).LastWriteTime -gt (Get-Item '%JAR%').LastWriteTime) { exit 1 } else { exit 0 }"
  if errorlevel 1 set "NEED_BUILD=1"
)

if "%NEED_BUILD%"=="1" (
  echo [1/3] Rebuilding jar with maven ...
  if not exist "%MVN%" (
    echo [ERROR] maven not found: %MVN%
    echo Open the project in IntelliJ and run  mvn package -DskipTests  once.
    pause
    exit /b 1
  )
  call "%MVN%" -q -DskipTests package
  if errorlevel 1 (
    echo [ERROR] build failed, see output above.
    pause
    exit /b 1
  )
) else (
  echo [1/3] Jar is up to date, skip build.
)

rem ---------- 2) redis (optional) -----------------------------------------
echo [2/3] Checking redis ...
if exist "%REDIS_HOME%\redis-cli.exe" (
  "%REDIS_HOME%\redis-cli.exe" ping >nul 2>&1
  if errorlevel 1 (
    echo        redis not running, starting in background ...
    start "redis" /min "%REDIS_HOME%\redis-server.exe" --port 6379 --dir "%REDIS_HOME%"
    ping -n 3 127.0.0.1 >nul
  ) else (
    echo        redis is running.
  )
) else (
  echo        redis-cli not found, skip ^(app falls back to local cache^).
)

rem ---------- 3) start app ------------------------------------------------
echo [3/3] Starting Spring Boot on http://localhost:8080 ...
start "SpeakMate" "%JAVA%" -jar "%JAR%"

echo        waiting for port 8080 ...
set "READY=0"
for /l %%i in (1,1,60) do (
  if "!READY!"=="0" (
    powershell -NoProfile -Command "try { $c=New-Object Net.Sockets.TcpClient; $c.Connect('127.0.0.1',8080); $c.Close(); exit 0 } catch { exit 1 }" >nul 2>&1
    if not errorlevel 1 set "READY=1"
    if "!READY!"=="0" ping -n 2 127.0.0.1 >nul
  )
)

if "!READY!"=="1" (
  echo        up. opening browser ...
  rem ?v= random number makes the browser fetch a fresh index.html instead of a cached one
  powershell -NoProfile -Command "Start-Process ('http://localhost:8080/?v=' + (Get-Random))"
) else (
  echo        port 8080 not ready after 60s. check the SpeakMate window for errors.
  pause
)
exit /b 0