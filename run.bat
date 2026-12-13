@echo off
cd /d "%~dp0"
chcp 65001 >nul

if not exist bin mkdir bin

echo Mengompilasi NemuTeks...
javac -encoding UTF-8 -cp "lib\*" -d bin src\nemuteks\*.java src\nemuteks\jaringan\*.java src\nemuteks\gui\*.java

if errorlevel 1 goto gagal

if /I "%~1"=="server" goto server
if /I "%~1"=="cli" goto cli

echo Menjalankan aplikasi...
java -Dfile.encoding=UTF-8 -cp "bin;lib\*" nemuteks.Main
goto selesai

:server
shift
echo Server komunitas berjalan...
java -Dfile.encoding=UTF-8 -cp "bin;lib\*" nemuteks.Main --server %1
goto selesai

:cli
shift
java -Dfile.encoding=UTF-8 -cp "bin;lib\*" nemuteks.Main --cli %1 %2 %3 %4 %5 %6 %7 %8 %9
goto selesai

:gagal
echo.
echo Kompilasi gagal. Pastikan JDK sudah terpasang.
pause
exit /b 1

:selesai
pause