@echo off
setlocal

REM =====================
REM Executive Report Runner (v2)
REM Simplified control flow to avoid 'not was unexpected' errors
REM =====================

REM Resolve project root to this script's directory
set "SCRIPT_DIR=%~dp0"
cd /d "%SCRIPT_DIR%"

REM --- Arguments (optional) ---
REM %1 = input JSON path (default: cucumber-report.json)
REM %2 = output HTML path (default: ExecutiveReport.html)
REM %3 = skipNlp flag: true/false (default: false)
set "INPUT=%~1"
set "OUTPUT=%~2"
set "SKIPNLP=%~3"
if "%INPUT%"=="" set "INPUT=cucumber-report.json"
if "%OUTPUT%"=="" set "OUTPUT=ExecutiveReport.html"
if "%SKIPNLP%"=="" set "SKIPNLP=false"

echo.
echo === Executive Report Builder (v2) ===
echo Project: executive-report-spark-nlp
echo Input : %INPUT%
echo Output: %OUTPUT%
echo skipNlp: %SKIPNLP%
echo.

echo [1/3] Checking tools...

where mvn >NUL 2>&1
if %errorlevel% NEQ 0 goto :MVN_MISSING

where java >NUL 2>&1
if %errorlevel% NEQ 0 goto :JAVA_MISSING

echo [2/3] Building Maven project (skipTests)...
mvn -q -DskipTests package
if %errorlevel% NEQ 0 goto :BUILD_FAILED

set "JAR=target\executive-report-1.0.0-shaded.jar"
if exist "%JAR%" goto :AFTER_BUILD
echo ERROR: Built jar not found: %JAR%
goto :END_FAIL

:AFTER_BUILD
REM Detect spark-submit if available
set "USE_SPARK_SUBMIT=%USE_SPARK_SUBMIT%"
if "%USE_SPARK_SUBMIT%"=="" set "USE_SPARK_SUBMIT=0"

set "HAS_SPARK=0"
where spark-submit >NUL 2>&1
if %errorlevel% EQU 0 set "HAS_SPARK=1"

if "%USE_SPARK_SUBMIT%"=="1" if "%HAS_SPARK%"=="1" goto :RUN_SPARK

:RUN_JAVA
echo [2.5/3] Running with java -jar...
java -jar "%JAR%" --input "%INPUT%" --output "%OUTPUT%" --skipNlp %SKIPNLP%
if %errorlevel% NEQ 0 goto :RUN_FAILED
goto :DONE

:RUN_SPARK
echo [2.5/3] Running with spark-submit...
spark-submit --class com.atomiq.exec.App "%JAR%" --input "%INPUT%" --output "%OUTPUT%" --skipNlp %SKIPNLP%
if %errorlevel% NEQ 0 goto :RUN_FAILED
goto :DONE

:MVN_MISSING
echo ERROR: Apache Maven (mvn) not found in PATH. Install from https://maven.apache.org/
goto :END_FAIL

:JAVA_MISSING
echo ERROR: Java not found in PATH. Install JDK 17+ and retry.
goto :END_FAIL

:BUILD_FAILED
echo ERROR: Maven build failed.
goto :END_FAIL

:RUN_FAILED
echo ERROR: Execution failed.
goto :END_FAIL

:DONE
echo.
echo [3/3] Done. Report: "%OUTPUT%"
goto :END_OK

:END_FAIL
endlocal
exit /b 1

:END_OK
endlocal
exit /b 0
