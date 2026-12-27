@echo off
rem Windows: derler ve baslatir
cd /d "%~dp0"
if not exist out mkdir out
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/teknikservis/Uygulama.java
if errorlevel 1 (
  echo Derlenemedi. JDK 17 veya ustunun kurulu ve PATH icinde oldugunu kontrol edin.
  pause
  exit /b 1
)
java -cp "out;src/main/resources;lib/*" teknikservis.Uygulama
pause
