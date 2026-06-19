@echo off
setlocal
chcp 65001 >nul

echo ========================================
echo  WoW Sirus Auction Client — клиент синхронизации
echo ========================================
echo.

REM ============================================
REM  WoW Sirus Auction Client
REM  Настройте три переменные ниже
REM ============================================

:: Укажите путь
:: если запускаете через лаунчер, то менять не нужно
set JAVA_HOME=..\..\jre\jdk-21.0.11+10-jre

:: СКОПИРУЙТЕ_КЛЮЧ_ИЗ_ЛИЧНОГО_КАБИНЕТА
set KEY=

:: C:\Games\Sirus\WTF\Account\ВАШ_АККАУНТ\SavedVariables\Auctionator.lua
set AUCTION_PATH=C:\games\Sirus\game\World of Warcraft Sirus\WTF\Account\SKATEBOARD911\SavedVariables\Auctionator.lua

REM ============================================

set SERVER_IP=namibios.ru

set SERVER_PORT=443

:: Как часто синхронизировать цены.
:: Время задержки указывается в секундах.
:: По умолчанию 300 секунд = 5 минут.
set PRICE_SCHEDULE=300

:: Как часто синхронизировать выставленные лоты.
:: Время задержки указывается в секундах.
:: По умолчанию 300 секунд = 5 минут.
set HISTORY_SCHEDULE=300

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo.
    echo [ОШИБКА] Java не найдена!
    echo Текущий путь: %JAVA_HOME%
    echo Установите параметр JAVA_HOME=
    echo.
)

if "%KEY%"=="" (
    echo [ОШИБКА] Ключ синхронизации не настроен!
    echo Установите параметр KEY=
    echo.
)

if not exist "%AUCTION_PATH" (
    echo [ОШИБКА] Файл Auctionator.lua не найден!
    echo Текущий путь: %AUCTION_PATH%
    echo Установите параметр AUCTION_PATH=
    echo.
)

%JAVA_HOME%\bin\java -Dhost=%SERVER_IP% ^
    -Dport=%SERVER_PORT% ^
    -Dkey=%KEY% ^
    -Dauction.path="%AUCTION_PATH%" ^
    -Dschedule.price=%PRICE_SCHEDULE% ^
    -Dschedule.history=%HISTORY_SCHEDULE% ^
    -classpath wow-sirus-auction-client.jar;libs\* ^
    ru.namibios.Application

echo.
echo Нажмите любую клавишу для выхода...
pause >nul