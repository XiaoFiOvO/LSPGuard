@echo off
setlocal enabledelayedexpansion
set "PROJ=%~dp0"
set "BUILD=%PROJ%build"
set "ANDROID_HOME=D:\app\sdk"
set "ANDROID_BUILD_TOOLS=D:\app\bt\android-14"
set "ANDROID_JAR=%ANDROID_HOME%\platforms\android-33\android.jar"

if exist "%BUILD%" rd /s /q "%BUILD%"
mkdir "%BUILD%\classes"
mkdir "%BUILD%\dex"
mkdir "%BUILD%\gen"

"%ANDROID_BUILD_TOOLS%\aapt2.exe" link -o "%BUILD%\base.apk" -I "%ANDROID_JAR%" --manifest "%PROJ%AndroidManifest.xml" --java "%BUILD%\gen" --min-sdk-version 24 --target-sdk-version 33
if errorlevel 1 exit /b 1

( for /r "%PROJ%java" %%F in (*.java) do (
    set "SRC=%%~fF"
    set "SRC=!SRC:\=/!"
    echo "!SRC!"
) ) > "%BUILD%\srcs.txt"
set "GEN_R=%BUILD%\gen\com\lspguard\servicetest\R.java"
set "GEN_R=!GEN_R:\=/!"
echo "!GEN_R!" >> "%BUILD%\srcs.txt"
"%JAVA_HOME%\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath "%ANDROID_JAR%" -classpath "%ANDROID_JAR%" -d "%BUILD%\classes" @"%BUILD%\srcs.txt"
if errorlevel 1 exit /b 1

"%JAVA_HOME%\bin\jar.exe" cf "%BUILD%\classes.jar" -C "%BUILD%\classes" .
call "%ANDROID_BUILD_TOOLS%\d8.bat" --min-api 24 --lib "%ANDROID_JAR%" --output "%BUILD%\dex" "%BUILD%\classes.jar"
if errorlevel 1 exit /b 1

python -I "D:\app\lspguard-container\tools\add_dex.py" "%BUILD%\base.apk" "%BUILD%\dex\classes.dex"
if errorlevel 1 exit /b 1

"%ANDROID_BUILD_TOOLS%\zipalign.exe" -p -f 4 "%BUILD%\base.apk" "%BUILD%\aligned.apk"
if errorlevel 1 exit /b 1

call "%ANDROID_BUILD_TOOLS%\apksigner.bat" sign --ks "D:\app\lspguard-container\release.jks" --ks-pass pass:android --key-pass pass:android --ks-key-alias lspguard --min-sdk-version 24 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out "%PROJ%ServiceTest.apk" "%BUILD%\aligned.apk"
if errorlevel 1 exit /b 1
echo SERVICE_TEST_OK
