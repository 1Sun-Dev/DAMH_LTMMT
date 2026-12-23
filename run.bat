@echo off
REM Bien dich va chay server.  Cach dung: run.bat [cong]   (mac dinh 8080)
chcp 65001 >nul
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath src -d out src\chat\Main.java
if errorlevel 1 (
  echo Bien dich that bai.
  pause
  exit /b 1
)
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out chat.Main %*
