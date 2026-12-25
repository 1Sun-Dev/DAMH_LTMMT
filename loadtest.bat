@echo off
REM Bien dich va chay cong cu thu tai (server rieng, du lieu tam).
REM Cach dung: loadtest.bat [--levels 50,100,200,400] [--seconds 20] [--rate 1] [--out loadtest_ketqua.csv]
chcp 65001 >nul
cd /d "%~dp0"
if exist out-loadtest rmdir /s /q out-loadtest
mkdir out-loadtest
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath Backend -d out-loadtest Backend\Main.java test\LoadTest.java
if errorlevel 1 exit /b 1
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out-loadtest LoadTest %*
