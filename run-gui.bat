@echo off
REM Maven-free way to run the GUI on Windows.
REM 1) Download the JavaFX SDK from https://openjfx.io and unzip it.
REM 2) Set JAVAFX_LIB to its lib folder, e.g.  set JAVAFX_LIB=C:\javafx-sdk-21\lib
REM Optional: set JDBC_JARS=C:\libs\sqlite-jdbc.jar;C:\libs\slf4j-api.jar  (SQLite database; otherwise a text file is used)
cd /d "%~dp0"
if "%JAVAFX_LIB%"=="" (echo Set JAVAFX_LIB to your JavaFX SDK lib folder first. & exit /b 1)
if exist out rmdir /s /q out
mkdir out
dir /s /b src\main\java\*.java > sources.txt
javac --module-path "%JAVAFX_LIB%" --add-modules javafx.controls -d out @sources.txt
del sources.txt
xcopy /e /i /y src\main\resources out >nul
java --module-path "%JAVAFX_LIB%" --add-modules javafx.controls -cp "out;%JDBC_JARS%" ui.fx.Launcher %*
