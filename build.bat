@echo off
rem Builds SplitAll using the JDK installed by the setup session.
rem Usage: build.bat assembleDebug   |   build.bat test   |   build.bat clean
set "JAVA_HOME=%LOCALAPPDATA%\Java\splitall-jdk\jdk-21.0.13+9"
if not exist "%JAVA_HOME%\bin\java.exe" (
    echo JDK not found at %JAVA_HOME%
    echo Install Android Studio, or a JDK 17+, and set JAVA_HOME.
    exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"
call gradlew.bat %*
