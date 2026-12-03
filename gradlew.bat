@rem
@rem Gradle wrapper startup script for Windows.
@rem

@if "%DEBUG%"=="" @echo off
@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

set DEFAULT_JVM_OPTS=-Xmx64m

if not "%JAVA_HOME%"=="" goto setJavaHome
echo JAVA_HOME not found >&2
exit /b 1

:setJavaHome
set JAVACMD=%JAVA_HOME%\bin\java.exe

if not exist "%JAVACMD%" goto fileNotFound

set WRAPPER_JAR=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar

if exist "%WRAPPER_JAR%" goto run
echo Gradle Wrapper JAR not found at %WRAPPER_JAR% >&2
echo Please open this project in Android Studio. >&2
exit /b 1

:run
"%JAVACMD%" %DEFAULT_JVM_OPTS% -jar "%WRAPPER_JAR%" %*

:end
@rem End of script
