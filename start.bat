@echo off
setlocal
cd /d "%~dp0tour-editor"
if not defined MUSEUM_PYTHON if exist "..\.venv\Scripts\python.exe" set "MUSEUM_PYTHON=%CD%\..\.venv\Scripts\python.exe"
if not defined MUSEUM_PYTHON set "MUSEUM_PYTHON=python"
set "JAVAC_PATH="
for %%I in (javac.exe) do set "JAVAC_PATH=%%~$PATH:I"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC_PATH=%JAVA_HOME%\bin\javac.exe"
if not defined JAVAC_PATH (
 echo Install JDK 21 and add javac to PATH.
 pause
 exit /b 1
)
for %%I in ("%JAVAC_PATH%") do set "JAVA_BIN=%%~dpI"
if not exist "target\dependency\sqlite-jdbc-*.jar" (
 call :dependencies
 if errorlevel 1 goto failed
)
if not exist "target\classes" mkdir "target\classes"
"%JAVAC_PATH%" -encoding UTF-8 --release 21 -cp "target\dependency\*" -d target\classes src\main\java\ru\museum\*.java
if errorlevel 1 goto failed
"%JAVA_BIN%java.exe" -cp "src\main\resources;target\classes;target\dependency\*" ru.museum.Web %*
if not errorlevel 1 exit /b 0
:failed
pause
exit /b 1

:dependencies
set "MVN=mvn.cmd"
for /d %%D in ("%ProgramFiles%\JetBrains\IntelliJ IDEA*") do if exist "%%~fD\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" set "MVN=%%~fD\plugins\maven-plugin\lib\maven3\bin\mvn.cmd"
set "JAVA_HOME=%JAVA_BIN%.."
call "%MVN%" -q compile dependency:copy-dependencies -DincludeScope=runtime
exit /b %errorlevel%

