@echo off
REM Bien dich va chay server.  Cach dung: run.bat [cong]   (mac dinh 8080)
chcp 65001 >nul
cd /d "%~dp0"
REM Co data\mophong thi bat server kem khach mau de test. Thu muc nay khong nam trong git.
if exist data\mophong\mophong.js if "%~2"=="" (
  node data\mophong\mophong.js %1
  if errorlevel 1 pause
  exit /b
)
if exist out rmdir /s /q out
mkdir out
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath Backend -d out Backend\Main.java
if errorlevel 1 (
  echo Bien dich that bai.
  pause
  exit /b 1
)
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out Main %*
