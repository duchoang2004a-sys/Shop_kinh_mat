@rem Gradle startup script for Windows
@echo off
setlocal
set DIRNAME=%~dp0
set WRAPPER_JAR=%DIRNAME%gradle\wrapper\gradle-wrapper.jar

if exist "%WRAPPER_JAR%" (
  java -Xmx2048m -Dorg.gradle.appname="gradlew" -classpath "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*
  exit /b %ERRORLEVEL%
)

where gradle >nul 2>nul
if %ERRORLEVEL% EQU 0 (
  gradle %*
  exit /b %ERRORLEVEL%
)

echo ERROR: Neither gradle\wrapper\gradle-wrapper.jar nor system gradle was found.
echo Open this project in Android Studio (Gradle 8.9 + JDK 17).
exit /b 1
