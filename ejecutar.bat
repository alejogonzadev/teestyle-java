@echo off
REM Inicia la tienda en http://localhost:8080
cd /d "%~dp0"
chcp 65001 >nul
if not exist build call compilar.bat
java -Dstdout.encoding=UTF-8 -cp build co.teestyle.Main
