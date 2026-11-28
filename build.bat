@echo off
setlocal enabledelayedexpansion

rem LSP Guard build script
rem Required: JAVA_HOME, ANDROID_HOME (or ANDROID_SDK_ROOT), Python 3
rem Optional: ANDROID_BUILD_TOOLS, ANDROID_NDK, KEYSTORE_PASS, KEY_ALIAS

set "PROJ=%~dp0"
set "BUILD=%PROJ%build"

if not defined JAVA_HOME (
    echo MISSING_JAVA_HOME
    exit /b 1
)
if not exist "%JAVA_HOME%\bin\javac.exe" (
    echo INVALID_JAVA_HOME
    exit /b 1
)

if not defined ANDROID_HOME if defined ANDROID_SDK_ROOT set "ANDROID_HOME=%ANDROID_SDK_ROOT%"
if not defined ANDROID_HOME (
    echo MISSING_ANDROID_HOME
    exit /b 1
)

if not defined ANDROID_BUILD_TOOLS (
    for /f "delims=" %%D in ('dir /b /ad /o-n "%ANDROID_HOME%\build-tools" 2^>nul') do (
        if exist "%ANDROID_HOME%\build-tools\%%D\aapt2.exe" (
            set "ANDROID_BUILD_TOOLS=%ANDROID_HOME%\build-tools\%%D"
            goto :bt_found
        )
    )
)
:bt_found
if not defined ANDROID_BUILD_TOOLS (
    echo MISSING_BUILD_TOOLS
    exit /b 1
)
if not exist "%ANDROID_BUILD_TOOLS%\aapt2.exe" (
    echo INVALID_BUILD_TOOLS
    exit /b 1
)

set "ANDROID_JAR=%ANDROID_HOME%\platforms\android-33\android.jar"
if not exist "%ANDROID_JAR%" (
    for /f "delims=" %%D in ('dir /b /ad /o-n "%ANDROID_HOME%\platforms" 2^>nul') do (
        if exist "%ANDROID_HOME%\platforms\%%D\android.jar" (
            set "ANDROID_JAR=%ANDROID_HOME%\platforms\%%D\android.jar"
            goto :jar_found
        )
    )
)
:jar_found
if not exist "%ANDROID_JAR%" (
    echo MISSING_ANDROID_JAR
    exit /b 1
)

if not defined KEYSTORE_PASS set "KEYSTORE_PASS=android"
if not defined KEY_ALIAS set "KEY_ALIAS=lspguard"

set "PATH=%JAVA_HOME%\bin;%PATH%"
set "PYTHON=python"

echo [1/10] clean ...
if exist "%BUILD%\classes" rd /s /q "%BUILD%\classes"
if exist "%BUILD%\stubclasses" rd /s /q "%BUILD%\stubclasses"
if exist "%BUILD%\dex" rd /s /q "%BUILD%\dex"
if exist "%BUILD%\gen" rd /s /q "%BUILD%\gen"
if exist "%BUILD%\res.zip" del /f /q "%BUILD%\res.zip"
if exist "%BUILD%\base.apk" del /f /q "%BUILD%\base.apk"
if exist "%BUILD%\aligned.apk" del /f /q "%BUILD%\aligned.apk"
if exist "%BUILD%\classes.jar" del /f /q "%BUILD%\classes.jar"
if exist "%BUILD%\LSPGuard.apk" del /f /q "%BUILD%\LSPGuard.apk"
if not exist "%BUILD%" mkdir "%BUILD%"
if not exist "%BUILD%\classes" mkdir "%BUILD%\classes"
if not exist "%BUILD%\stubclasses" mkdir "%BUILD%\stubclasses"
if not exist "%BUILD%\dex" mkdir "%BUILD%\dex"
if not exist "%BUILD%\gen" mkdir "%BUILD%\gen"

echo [2/10] native ...
set "NDK="
if defined ANDROID_NDK if exist "%ANDROID_NDK%\toolchains\llvm\prebuilt\windows-x86_64\bin\clang.exe" set "NDK=%ANDROID_NDK%"
if not defined NDK (
    for /f "delims=" %%D in ('dir /b /ad /o-n "%ANDROID_HOME%\ndk" 2^>nul') do (
        if exist "%ANDROID_HOME%\ndk\%%D\toolchains\llvm\prebuilt\windows-x86_64\bin\clang.exe" (
            set "NDK=%ANDROID_HOME%\ndk\%%D"
            goto :ndk_found
        )
    )
)
:ndk_found
if defined NDK (
    set "CLANG=%NDK%\toolchains\llvm\prebuilt\windows-x86_64\bin\clang.exe"
    set "SYSROOT=%NDK%\toolchains\llvm\prebuilt\windows-x86_64\sysroot"
    if not exist "%PROJ%assets\native\arm64-v8a" mkdir "%PROJ%assets\native\arm64-v8a"
    if not exist "%PROJ%assets\native\armeabi-v7a" mkdir "%PROJ%assets\native\armeabi-v7a"
    if not exist "%PROJ%assets\native\x86_64" mkdir "%PROJ%assets\native\x86_64"
    if not exist "%PROJ%assets\native\x86" mkdir "%PROJ%assets\native\x86"
    "!CLANG!" --target=aarch64-linux-android24 --sysroot="!SYSROOT!" -shared -fPIC -O2 -Wl,-z,max-page-size=16384 -o "%PROJ%assets\native\arm64-v8a\liblspguard.so" "%PROJ%native\lspguard.c"
    if errorlevel 1 goto :err
    "!CLANG!" --target=armv7a-linux-androideabi24 --sysroot="!SYSROOT!" -shared -fPIC -O2 -Wl,-z,max-page-size=16384 -o "%PROJ%assets\native\armeabi-v7a\liblspguard.so" "%PROJ%native\lspguard.c"
    if errorlevel 1 goto :err
    "!CLANG!" --target=x86_64-linux-android24 --sysroot="!SYSROOT!" -shared -fPIC -O2 -Wl,-z,max-page-size=16384 -o "%PROJ%assets\native\x86_64\liblspguard.so" "%PROJ%native\lspguard.c"
    if errorlevel 1 goto :err
    "!CLANG!" --target=i686-linux-android24 --sysroot="!SYSROOT!" -shared -fPIC -O2 -Wl,-z,max-page-size=16384 -o "%PROJ%assets\native\x86\liblspguard.so" "%PROJ%native\lspguard.c"
    if errorlevel 1 goto :err
) else (
    echo NDK_NOT_FOUND_USING_PREBUILT_SO
    if not exist "%PROJ%assets\native\arm64-v8a\liblspguard.so" (
        echo MISSING_PREBUILT_NATIVE
        exit /b 1
    )
)

echo [3/10] aapt2 compile ...
"%ANDROID_BUILD_TOOLS%\aapt2.exe" compile --dir "%PROJ%res" -o "%BUILD%\res.zip"
if errorlevel 1 goto :err

echo [4/10] aapt2 link ...
"%ANDROID_BUILD_TOOLS%\aapt2.exe" link -o "%BUILD%\base.apk" -I "%ANDROID_JAR%" --manifest "%PROJ%AndroidManifest.xml" -R "%BUILD%\res.zip" --java "%BUILD%\gen" --auto-add-overlay --min-sdk-version 24 --target-sdk-version 33 -A "%PROJ%assets"
if errorlevel 1 goto :err

echo [5/10] javac stubs ...
( for /r "%PROJ%stubs" %%F in (*.java) do (
    set "SRC=%%~fF"
    set "SRC=!SRC:\=/!"
    echo "!SRC!"
) ) > "%BUILD%\stubs.txt"
"%JAVA_HOME%\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "%ANDROID_JAR%" -d "%BUILD%\stubclasses" @"%BUILD%\stubs.txt"
if errorlevel 1 goto :err

echo [6/10] javac module ...
( for /r "%PROJ%java" %%F in (*.java) do (
    set "SRC=%%~fF"
    set "SRC=!SRC:\=/!"
    echo "!SRC!"
) ) > "%BUILD%\srcs.txt"
set "GEN_R=%BUILD%\gen\io\github\xiaofiovo\lspguard\R.java"
set "GEN_R=!GEN_R:\=/!"
echo "!GEN_R!" >> "%BUILD%\srcs.txt"
"%JAVA_HOME%\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "%ANDROID_JAR%" -classpath "%ANDROID_JAR%;%BUILD%\stubclasses" -d "%BUILD%\classes" @"%BUILD%\srcs.txt"
if errorlevel 1 goto :err

echo [7/10] d8 ...
"%JAVA_HOME%\bin\jar.exe" cf "%BUILD%\classes.jar" -C "%BUILD%\classes" .
if errorlevel 1 goto :err
call "%ANDROID_BUILD_TOOLS%\d8.bat" --min-api 24 --lib "%ANDROID_JAR%" --output "%BUILD%\dex" "%BUILD%\classes.jar"
if errorlevel 1 goto :err

echo [8/10] pack dex/assets ...
%PYTHON% -I "%PROJ%tools\add_dex.py" "%BUILD%\base.apk" "%BUILD%\dex\classes.dex" "%PROJ%assets\xposed_init"
if errorlevel 1 goto :err

echo [9/10] zipalign ...
"%ANDROID_BUILD_TOOLS%\zipalign.exe" -p -f 4 "%BUILD%\base.apk" "%BUILD%\aligned.apk"
if errorlevel 1 goto :err

echo [10/10] sign ...
if not exist "%PROJ%release.jks" (
    "%JAVA_HOME%\bin\keytool.exe" -genkeypair -v -keystore "%PROJ%release.jks" -alias "%KEY_ALIAS%" -keyalg RSA -keysize 2048 -validity 10000 -storepass "%KEYSTORE_PASS%" -keypass "%KEYSTORE_PASS%" -dname "CN=LSP Guard, OU=Dev, O=LSPGuard, C=CN"
    if errorlevel 1 goto :err
)
call "%ANDROID_BUILD_TOOLS%\apksigner.bat" sign --ks "%PROJ%release.jks" --ks-pass pass:%KEYSTORE_PASS% --key-pass pass:%KEYSTORE_PASS% --ks-key-alias "%KEY_ALIAS%" --min-sdk-version 24 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out "%BUILD%\LSPGuard.apk" "%BUILD%\aligned.apk"
if errorlevel 1 goto :err

call "%ANDROID_BUILD_TOOLS%\apksigner.bat" verify --verbose --print-certs "%BUILD%\LSPGuard.apk"
if errorlevel 1 goto :err

echo BUILD_OK
echo APK=%BUILD%\LSPGuard.apk
exit /b 0

:err
echo BUILD_FAILED
exit /b 1
