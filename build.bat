@echo off
rem Compiles the application and the tests (RGU ID 2522837). Requires JDK 17 or newer.
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out\main out\test
dir /s /b src\main\*.java > out\main-sources.txt
javac -Xlint:all -d out\main @out\main-sources.txt || exit /b 1
dir /s /b src\test\*.java > out\test-sources.txt
javac -Xlint:all -cp "out\main;lib\*" -d out\test @out\test-sources.txt || exit /b 1
echo Build OK
