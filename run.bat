@echo off
setlocal EnableExtensions

title Crave - Java Console Food Ordering System
cd /d "%~dp0"

rem Locate javac and java (prefer C:\Program Files\Java\jdk*\bin, fallback to PATH)
set "JAVA_BIN="
for /d %%D in ("C:\Program Files\Java\jdk*") do (
    if exist "%%~D\bin\javac.exe" if exist "%%~D\bin\java.exe" (
        set "JAVA_BIN=%%~D\bin"
    )
)

if not "%JAVA_BIN%"=="" (
    set "PATH=%JAVA_BIN%;%PATH%"
) else (
    where javac >nul 2>&1
    if errorlevel 1 (
        echo [ERROR] Java JDK ^(javac^) was not found.
        echo Please install JDK from https://adoptium.net/ or https://www.oracle.com/java/technologies/downloads/
        pause
        exit /b 1
    )
)

rem Ensure at least one MySQL JDBC driver jar exists in lib\
set "HAS_JAR=0"
for %%F in ("lib\*.jar") do set "HAS_JAR=1"

if "%HAS_JAR%"=="0" (
    echo [Setup] No MySQL JDBC driver .jar found in lib\.
    echo [Setup] Attempting to download mysql-connector-j-8.4.0.jar...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/8.4.0/mysql-connector-j-8.4.0.jar' -OutFile 'lib\mysql-connector-j-8.4.0.jar'"
    if exist "lib\mysql-connector-j-8.4.0.jar" (
        set "HAS_JAR=1"
        echo [Setup] Downloaded lib\mysql-connector-j-8.4.0.jar successfully.
    ) else (
        echo [WARNING] Could not download the JDBC jar automatically.
        echo Please download mysql-connector-j-*.jar and place it in: %~dp0lib\
    )
)

if not exist "out\" mkdir "out"

echo [Build] Compiling Crave Java sources...
javac -d out src\com\crave\*.java
if errorlevel 1 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)

echo [Run] Starting Crave...
echo.
java -cp "out;lib\*" com.crave.Main

echo.
pause
endlocal
