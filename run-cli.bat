@echo off
cd /d "%~dp0"
chcp 65001 >nul
echo Mengompilasi NemuTeks...
if not exist bin mkdir bin
javac -encoding UTF-8 -cp "lib\*" -d bin src\nemuteks\*.java src\nemuteks\jaringan\*.java src\nemuteks\gui\*.java
if errorlevel 1 (
    echo Kompilasi gagal. Pastikan JDK 8 atau lebih baru sudah terpasang.
    pause
    exit /b 1
)
echo.
java -Dfile.encoding=UTF-8 -cp "bin;lib\*" nemuteks.Main --cli %*
pause
