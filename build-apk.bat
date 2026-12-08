@echo off
setlocal enabledelayedexpansion
echo ===================================================
echo   Task Remember - Android APK Builder
echo ===================================================
echo.

set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ERROR] Android Studio Java (JBR) was not found at:
    echo "%JAVA_HOME%"
    pause
    exit /b 1
)

echo [1/3] Navigating to android project...
cd /d "%~dp0android"

echo [2/3] Building debug APK with Gradle...
call gradlew.bat assembleDebug

if %ERRORLEVEL% neq 0 (
    echo.
    echo [ERROR] Gradle build failed! Check errors above.
    pause
    exit /b %ERRORLEVEL%
)

echo [3/3] Copying APK to workspace root...
copy /Y "app\build\outputs\apk\debug\app-debug.apk" "..\TaskRemember.apk" >nul
copy /Y "app\build\outputs\apk\debug\app-debug.apk" "..\TaskPulse.apk" >nul

echo.
echo ===================================================
echo   BUILD SUCCESSFUL!
echo   APK ready: %~dp0TaskRemember.apk
echo ===================================================
echo.
pause
