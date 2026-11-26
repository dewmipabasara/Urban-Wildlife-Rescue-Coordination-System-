@echo off
cd /d "%~dp0"
call build.bat || exit /b 1
java -cp "out\main;out\test;lib\*" org.junit.runner.JUnitCore rescue.ModelAndValidationTest rescue.ServiceTest rescue.FileHandlingTest rescue.ConcurrencyTest rescue.ConsoleUITest
