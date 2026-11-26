@echo off
cd /d "%~dp0"
if not exist out\main\rescue\Main.class call build.bat || exit /b 1
java -cp out\main rescue.Main %*
