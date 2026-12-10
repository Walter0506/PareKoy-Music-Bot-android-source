@echo off
rem ==========================================================================
rem  Parekoy Music Bot - build.bat
rem  Double-click this file to build the signed Parekoy APK.
rem  First run: it downloads and sets up everything it needs (Java 17, the
rem  Android SDK, Gradle) into the "tools" folder next to this file. No admin.
rem  Later runs: it skips the setup and only builds your current code.
rem  The APK is signed with signing\debug.keystore and checked, then copied
rem  to the "output" folder.
rem ==========================================================================
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"
set "ROOT=%CD%"
title Parekoy build

rem ---- settings (change only if the project changes) ----
set "EXPECTED_SHA=436bbb34a14a586da77fae4e66f795570c296ad92432ab302170eec330b915ef"
set "PLATFORM=android-35"
set "BUILD_TOOLS=35.0.0"
set "BUILD_TOOLS_AGP=34.0.0"
set "JDK_URL=https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk"
set "CMDLINE_URL=https://dl.google.com/android/repository/commandlinetools-win-13114758_latest.zip"

set "TOOLS=%ROOT%\tools"
set "DL=%TOOLS%\downloads"
set "LOCAL_JDK=%TOOLS%\jdk17"
set "LOCAL_SDK=%TOOLS%\android-sdk"
set "OUT=%ROOT%\output"
set "APK=%ROOT%\app\build\outputs\apk\release\app-release.apk"

echo Parekoy build started.
echo Project folder: %ROOT%
echo.

rem ---- step 1: project files ----
echo Step 1 of 7: Checking the project files.
if not exist "%ROOT%\app\build.gradle" call :fail "app\build.gradle was not found. Put build.bat in the main Parekoy folder, the one that has the app and signing folders." & goto :end
if not exist "%ROOT%\signing\debug.keystore" call :fail "signing\debug.keystore is missing. Copy it back from the source zip or your private backup. Without it the APK would not install over the app on the phones." & goto :end
if not exist "%ROOT%\gradlew.bat" call :fail "gradlew.bat is missing. Copy gradlew.bat and the gradle folder back from the source zip." & goto :end
if not exist "%ROOT%\gradle\wrapper\gradle-wrapper.jar" call :fail "gradle\wrapper\gradle-wrapper.jar is missing. Copy the gradle folder back from the source zip." & goto :end
if not exist "%TOOLS%" mkdir "%TOOLS%"
if not exist "%DL%" mkdir "%DL%"
echo Project files are OK.
echo.

rem ---- step 2: Java 17 or newer ----
echo Step 2 of 7: Checking Java.
set "USE_JDK="
if exist "%LOCAL_JDK%\bin\java.exe" set "USE_JDK=%LOCAL_JDK%"
if not defined USE_JDK if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" if exist "%JAVA_HOME%\release" (
    findstr /r /c:"JAVA_VERSION=.1[7-9]" /c:"JAVA_VERSION=.2[0-9]" "%JAVA_HOME%\release" >nul 2>&1 && set "USE_JDK=%JAVA_HOME%"
)
if defined USE_JDK (
    echo Java found: !USE_JDK!
) else (
    echo Java 17 is not installed. Downloading it now, about 190 MB. Please wait, this can take several minutes.
    call :download "%JDK_URL%" "%DL%\jdk17.zip" || (call :fail "Java could not be downloaded. Check the internet connection and run build.bat again." & goto :end)
    echo Unpacking Java.
    if exist "%TOOLS%\jdk-unpack" rmdir /s /q "%TOOLS%\jdk-unpack"
    call :unzip "%DL%\jdk17.zip" "%TOOLS%\jdk-unpack" || (call :fail "Java could not be unpacked. Delete the tools folder and run build.bat again." & goto :end)
    for /d %%D in ("%TOOLS%\jdk-unpack\*") do if exist "%%D\bin\java.exe" move "%%D" "%LOCAL_JDK%" >nul
    rmdir /s /q "%TOOLS%\jdk-unpack" 2>nul
    if not exist "%LOCAL_JDK%\bin\java.exe" call :fail "Java was downloaded but java.exe was not found in it. Delete the tools folder and run build.bat again." & goto :end
    del "%DL%\jdk17.zip" 2>nul
    set "USE_JDK=%LOCAL_JDK%"
    echo Java 17 is installed in the tools folder.
)
set "JAVA_HOME=%USE_JDK%"
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo.

rem ---- step 3: Android SDK ----
echo Step 3 of 7: Checking the Android SDK.
set "USE_SDK="
if exist "%LOCAL_SDK%\cmdline-tools\latest\bin\sdkmanager.bat" set "USE_SDK=%LOCAL_SDK%"
if not defined USE_SDK if defined ANDROID_HOME if exist "%ANDROID_HOME%\platforms\%PLATFORM%" if exist "%ANDROID_HOME%\build-tools\%BUILD_TOOLS%\apksigner.bat" set "USE_SDK=%ANDROID_HOME%"
if not defined USE_SDK if exist "%LOCALAPPDATA%\Android\Sdk\platforms\%PLATFORM%" if exist "%LOCALAPPDATA%\Android\Sdk\build-tools\%BUILD_TOOLS%\apksigner.bat" set "USE_SDK=%LOCALAPPDATA%\Android\Sdk"
if not defined USE_SDK (
    echo The Android SDK is not installed. Downloading the Android command-line tools, about 150 MB. Please wait.
    call :download "%CMDLINE_URL%" "%DL%\cmdline-tools.zip" || (call :fail "The Android command-line tools could not be downloaded. Check the internet connection and run build.bat again." & goto :end)
    echo Unpacking the Android command-line tools.
    if exist "%TOOLS%\cmd-unpack" rmdir /s /q "%TOOLS%\cmd-unpack"
    call :unzip "%DL%\cmdline-tools.zip" "%TOOLS%\cmd-unpack" || (call :fail "The Android command-line tools could not be unpacked. Delete the tools folder and run build.bat again." & goto :end)
    if not exist "%LOCAL_SDK%\cmdline-tools" mkdir "%LOCAL_SDK%\cmdline-tools"
    if exist "%LOCAL_SDK%\cmdline-tools\latest" rmdir /s /q "%LOCAL_SDK%\cmdline-tools\latest"
    move "%TOOLS%\cmd-unpack\cmdline-tools" "%LOCAL_SDK%\cmdline-tools\latest" >nul
    rmdir /s /q "%TOOLS%\cmd-unpack" 2>nul
    if not exist "%LOCAL_SDK%\cmdline-tools\latest\bin\sdkmanager.bat" call :fail "sdkmanager.bat was not found after unpacking. Delete the tools folder and run build.bat again." & goto :end
    del "%DL%\cmdline-tools.zip" 2>nul
    set "USE_SDK=%LOCAL_SDK%"
)
set "ANDROID_HOME=%USE_SDK%"
set "ANDROID_SDK_ROOT=%USE_SDK%"
set "SDKMANAGER=%ANDROID_HOME%\cmdline-tools\latest\bin\sdkmanager.bat"
set "NEED_SDK="
if not exist "%ANDROID_HOME%\platforms\%PLATFORM%\android.jar" set "NEED_SDK=1"
if not exist "%ANDROID_HOME%\build-tools\%BUILD_TOOLS%\apksigner.bat" set "NEED_SDK=1"
if not exist "%ANDROID_HOME%\build-tools\%BUILD_TOOLS_AGP%" set "NEED_SDK=1"
if defined NEED_SDK (
    if not exist "%SDKMANAGER%" call :fail "Some Android SDK parts are missing in %ANDROID_HOME% and it has no sdkmanager. Delete the tools folder, clear ANDROID_HOME, and run build.bat again." & goto :end
    echo Accepting the Android SDK licenses.
    (for /l %%i in (1,1,40) do @echo y) | call "%SDKMANAGER%" --sdk_root="%ANDROID_HOME%" --licenses >"%TOOLS%\sdk-licenses.txt" 2>&1
    echo Installing Android %PLATFORM% and build-tools %BUILD_TOOLS%. This downloads about 150 MB more. Please wait.
    call "%SDKMANAGER%" --sdk_root="%ANDROID_HOME%" "platforms;%PLATFORM%" "build-tools;%BUILD_TOOLS%" "build-tools;%BUILD_TOOLS_AGP%" >"%TOOLS%\sdk-install.txt" 2>&1
    if not exist "%ANDROID_HOME%\platforms\%PLATFORM%\android.jar" call :fail "Android %PLATFORM% was not installed. See tools\sdk-install.txt for the reason." & goto :end
    if not exist "%ANDROID_HOME%\build-tools\%BUILD_TOOLS%\apksigner.bat" call :fail "build-tools %BUILD_TOOLS% was not installed. See tools\sdk-install.txt for the reason." & goto :end
)
echo Android SDK found: %ANDROID_HOME%
set "APKSIGNER=%ANDROID_HOME%\build-tools\%BUILD_TOOLS%\apksigner.bat"
set "SDKDIR_FWD=%ANDROID_HOME:\=/%"
> "%ROOT%\local.properties" echo sdk.dir=%SDKDIR_FWD%
echo local.properties written.
echo.

rem ---- step 4: your code (git) ----
echo Step 4 of 7: Checking your code.
set "HAVE_GIT="
where git >nul 2>&1 && if exist "%ROOT%\.git" set "HAVE_GIT=1"
if defined HAVE_GIT (
    for /f "delims=" %%L in ('git log -1 --oneline 2^>nul') do echo Latest commit: %%L
    set "CHANGED=0"
    for /f %%C in ('git status --porcelain 2^>nul ^| find /c /v ""') do set "CHANGED=%%C"
    if not "!CHANGED!"=="0" echo You also have !CHANGED! changed files that are not committed yet. They are built too, as they are now.
    set "REMOTE="
    for /f "delims=" %%R in ('git remote 2^>nul') do set "REMOTE=%%R"
    if defined REMOTE (
        if "!CHANGED!"=="0" (
            choice /c YN /n /t 20 /d N /m "Get the newest commits from !REMOTE! first? Press Y for yes or N for no. No is chosen in 20 seconds. "
            if !errorlevel!==1 (
                echo Getting the newest commits.
                git pull --ff-only
                if errorlevel 1 echo The pull did not work, so the code on this computer is built as it is.
            ) else (
                echo Not pulling. Building the code on this computer.
            )
        ) else (
            echo Not pulling, so your uncommitted changes stay as they are.
        )
    )
) else (
    echo Git is not installed or this folder has no git history. Building the files as they are.
)
echo.

rem ---- step 5: build ----
echo Step 5 of 7: Building the APK. The first build downloads Gradle and the libraries and can take 10 minutes or more. Later builds are faster.
if exist "%APK%" del "%APK%"
call "%ROOT%\gradlew.bat" --no-daemon --console=plain assembleRelease >"%TOOLS%\build-log.txt" 2>&1
if errorlevel 1 (
    echo The last lines of the build log:
    powershell -NoProfile -Command "Get-Content -Tail 25 '%TOOLS%\build-log.txt'" 2>nul
    call :fail "The build failed. The full log is in tools\build-log.txt." & goto :end
)
if not exist "%APK%" call :fail "The build said it finished but app-release.apk was not made. See tools\build-log.txt." & goto :end
echo The APK was built.
echo.

rem ---- step 6: check the signing key ----
echo Step 6 of 7: Checking the signing key.
call "%APKSIGNER%" verify --print-certs "%APK%" >"%TOOLS%\apk-certs.txt" 2>&1
if errorlevel 1 call :fail "apksigner says the APK signature is not valid. See tools\apk-certs.txt. Do not release this APK." & goto :end
findstr /i /c:"SHA-256 digest: %EXPECTED_SHA%" "%TOOLS%\apk-certs.txt" >nul
if errorlevel 1 (
    type "%TOOLS%\apk-certs.txt"
    call :fail "WRONG KEY. The APK is not signed with the Parekoy key, so it would not install over the app on the phones. Do not release it. Check that signing\debug.keystore is the one from the Parekoy source zip." & goto :end
)
echo The key is correct. It is the same key as Parekoy 1.9.3, so it installs over the app and keeps the saved servers.
echo.

rem ---- step 7: copy to output ----
echo Step 7 of 7: Copying the APK to the output folder.
set "VER="
for /f "tokens=2 delims='" %%V in ('findstr /c:"versionName" "%ROOT%\app\build.gradle"') do if not defined VER set "VER=%%V"
if not defined VER set "VER=unknown"
if not exist "%OUT%" mkdir "%OUT%"
copy /y "%APK%" "%OUT%\Parekoy-%VER%.apk" >nul
if errorlevel 1 call :fail "The APK could not be copied to the output folder. Close any program that has it open and run build.bat again." & goto :end
echo.
echo ==========================================================
echo SUCCESS. Parekoy %VER% is built and signed with the right key.
echo The APK is: output\Parekoy-%VER%.apk
echo ==========================================================
set "RESULT=0"
goto :end

rem ==========================================================================
:download
rem %1 = url, %2 = file. Uses curl (built into Windows 10 and 11), else PowerShell.
if exist "%~2" del "%~2"
where curl >nul 2>&1
if not errorlevel 1 (
    curl -L --fail --silent --show-error --retry 3 -o "%~2" "%~1"
    if not errorlevel 1 if exist "%~2" exit /b 0
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -UseBasicParsing -Uri '%~1' -OutFile '%~2'"
if exist "%~2" exit /b 0
exit /b 1

:unzip
rem %1 = zip file, %2 = folder. Uses tar (built into Windows 10 and 11), else PowerShell.
if not exist "%~2" mkdir "%~2"
where tar >nul 2>&1
if not errorlevel 1 (
    tar -xf "%~1" -C "%~2"
    if not errorlevel 1 exit /b 0
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Force -LiteralPath '%~1' -DestinationPath '%~2'"
exit /b %errorlevel%

:fail
echo.
echo ==========================================================
echo FAILED. %~1
echo ==========================================================
set "RESULT=1"
exit /b 1

:end
echo.
if not defined RESULT set "RESULT=1"
echo Press any key to close this window.
pause >nul
endlocal & exit /b %RESULT%
