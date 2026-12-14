@echo off
REM Ejecuta las pruebas unitarias y de aceptacion
cd /d "%~dp0"
chcp 65001 >nul
call compilar.bat
if errorlevel 1 exit /b 1
java -Dstdout.encoding=UTF-8 -cp build co.teestyle.EjecutarPruebas
