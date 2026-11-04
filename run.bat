@echo off
setlocal enabledelayedexpansion
chcp 65001 >nul

echo ========================================
echo  WoW Sirus Auction Client — клиент синхронизации
echo ========================================
echo.

REM ============================================
REM  Поиск Java.
REM  Имя папки с Java зависит от версии сборки, поэтому
REM  путь не зашит: берётся папка внутри ..\jre, в которой
REM  есть bin\java.exe. Если запускаете через лаунчер,
REM  менять здесь ничего не нужно.
REM ============================================
set "JAVA_HOME="
set /a JRE_COUNT=0

if exist "..\jre\bin\java.exe" (
    set "JAVA_HOME=..\jre"
    set /a JRE_COUNT+=1
)

for /d %%D in ("..\jre\*") do (
    if exist "%%~fD\bin\java.exe" (
        set "JAVA_HOME=%%~fD"
        set /a JRE_COUNT+=1
    )
)

if !JRE_COUNT! EQU 0 (
    echo [ОШИБКА] Java не найдена. Распакуйте JRE или JDK в папку ..\jre рядом с клиентом.
    echo Скачать JDK 25: https://download.java.net/openjdk/jdk25/ri/openjdk-25+36_windows-x64_bin.zip
    echo Внутри ..\jre должна лежать папка Java с подпапкой bin.
    echo.
    pause >nul
    exit /b 1
)

if !JRE_COUNT! GTR 1 (
    echo [ОШИБКА] В папке ..\jre найдено несколько версий Java.
    echo Оставьте только одну — иначе непонятно, какую использовать.
    echo.
    pause >nul
    exit /b 1
)

REM ============================================
REM  Ключ синхронизации и путь к игре
REM  задаются в окне программы, а не здесь.
REM  Они сохраняются в домашнем каталоге:
REM  %USERPROFILE%\.wow-circle-auction\config.properties
REM ============================================

if not exist "wow-sirus-auction-client.jar" (
    echo [ОШИБКА] Файл wow-sirus-auction-client.jar не найден! Убедитесь, что JAR-файл находится в той же папке, что и run.bat & echo. & pause >nul & exit /b 1
)

if not exist "libs" (
    echo [ОШИБКА] Папка libs не найдена! Папка libs с библиотеками должна быть рядом с run.bat & echo. & pause >nul & exit /b 1
)

"!JAVA_HOME!\bin\java" -classpath wow-sirus-auction-client.jar;libs\* ru.namibios.Application

echo.
echo Нажмите любую клавишу для выхода...
pause >nul
