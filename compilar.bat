@echo off
REM Compila el codigo fuente en la carpeta build\
cd /d "%~dp0"
if exist build rmdir /s /q build
dir /s /b src\*.java > build-fuentes.txt
javac -encoding UTF-8 -d build @build-fuentes.txt
if errorlevel 1 exit /b 1
del build-fuentes.txt
echo Compilacion terminada: clases en build\
