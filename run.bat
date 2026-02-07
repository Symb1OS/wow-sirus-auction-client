@echo off
setlocal

set SERVER_IP=namibios.ru

set SERVER_PORT=443

:: заменить на своё
set AUCTION_PATH=C:\games\Sirus\game\World of Warcraft Sirus\WTF\Account\SKATEBOARD911\SavedVariables\Auctionator.lua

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
    -Dauction.path="%AUCTION_PATH%" ^
    -Dschedule.price=%PRICE_SCHEDULE% ^
    -Dschedule.history=%HISTORY_SCHEDULE% ^
    -classpath wow-circle-auction-client.jar;libs\* ^
    ru.namibios.Application