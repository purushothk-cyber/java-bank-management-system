@echo off
setlocal
cd /d "%~dp0"

if not exist "target\java-bank-management-system-1.0.0.jar" (
    if not exist "target\classes\com\bank\WebMain.class" (
        echo Compiling Java Bank Management System...
        mkdir target\classes 2>nul
        xcopy /E /I /Y src\main\resources\* target\classes\ >nul
        for /r src\main\java %%f in (*.java) do @echo "%%f">> target\sources.txt
        javac --release 17 -d target\classes @target\sources.txt
        del target\sources.txt 2>nul
    )
    java -cp target\classes com.bank.WebMain %*
) else (
    java -jar target\java-bank-management-system-1.0.0.jar --web %*
)
