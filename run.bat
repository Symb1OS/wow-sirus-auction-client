@echo off
setlocal
chcp 65001 >nul

echo ========================================
echo  WoW Sirus Auction Client — клиент синхронизации
echo ========================================
echo.

set JAVA_HOME=..\..\jre\jdk-21.0.11+10-jre

set SERVER_IP=namibios.ru

set SERVER_PORT=443

:: Заменить на своё
:: Ключ можно получить в личном кабинете пользователя, в разделе Настройки > Синхронизация аукциона.
set KEY=

:: Заменить на своё
:: C:\World of Warcraft Sirus\WTF\Account\ACCOUNT_NAME\SavedVariables\Auctionator.lua
set AUCTION_PATH=

:: Как часто синхронизироть цены.
:: Время задержки указывается в секундах.
:: По умолчанию 300 секунд = 5 минут.
set PRICE_SCHEDULE=300

:: Как часто синхронизироть выставленные лоты.
:: Время задержки указывается в секундах.
:: По умолчанию 300 секунд = 5 минут.
set HISTORY_SCHEDULE=300

java -Dhost=%SERVER_IP% ^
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