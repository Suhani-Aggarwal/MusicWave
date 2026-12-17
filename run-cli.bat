@echo off
REM Terminal version (no JavaFX needed).
REM Optional: set JDBC_JARS=C:\libs\sqlite-jdbc.jar;C:\libs\slf4j-api.jar  to use the SQLite database
cd /d "%~dp0"
if exist out-cli rmdir /s /q out-cli
mkdir out-cli
(
  for /r src\main\java\model %%F in (*.java) do @echo %%~fF
  for /r src\main\java\service %%F in (*.java) do @echo %%~fF
  for %%F in (src\main\java\ui\*.java) do @echo %%~fF
  for /r src\main\java\util %%F in (*.java) do @echo %%~fF
) > sources.txt
javac --release 21 -d out-cli @sources.txt
if errorlevel 1 (
  del sources.txt
  exit /b 1
)
del sources.txt
java -cp "out-cli;%JDBC_JARS%" ui.MusicWaveApp
