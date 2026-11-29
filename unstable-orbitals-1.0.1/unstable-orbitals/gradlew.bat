@rem Minimal Gradle wrapper launcher (Windows).
@rem Needs gradle\wrapper\gradle-wrapper.jar. Generate it once with:  gradle wrapper --gradle-version 9.2.1
@echo off
setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
set APP_HOME=%DIRNAME%

if defined JAVA_HOME (
    set JAVA_EXE=%JAVA_HOME%\bin\java.exe
) else (
    set JAVA_EXE=java.exe
)

"%JAVA_EXE%" -version >NUL 2>&1
if errorlevel 1 (
    echo ERROR: Java was not found. Install Java 21 and/or set JAVA_HOME. 1>&2
    exit /b 1
)

set WRAPPER_JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
if not exist "%WRAPPER_JAR%" (
    echo ERROR: %WRAPPER_JAR% is missing. 1>&2
    echo Run "gradle wrapper --gradle-version 9.2.1" once to create it, or run "gradle build" directly. 1>&2
    exit /b 1
)

"%JAVA_EXE%" -Xmx64m -Xms64m "-Dorg.gradle.appname=gradlew" -classpath "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*
endlocal
