@echo off
REM Bien dich server + test va chay kiem thu tich hop.
chcp 65001 >nul
cd /d "%~dp0"
if exist out-test rmdir /s /q out-test
mkdir out-test
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath src -d out-test src\chat\Main.java test\chat\ChatTest.java
if errorlevel 1 exit /b 1
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out-test chat.ChatTest %*
