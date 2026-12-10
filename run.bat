@echo off
rem Compiles and runs the game without Maven (needs JDK 17+).
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\main\java\*.java > sources.txt
javac -d out @sources.txt
del sources.txt
java -cp out com.navalbattle.Main
