@echo off
setlocal

:: комментарий
set SERVER_IP=localhost

:: комментарий
set SERVER_PORT=8080

:: комментарий
set AUCTION_PATH=C:\games\Sirus\game\World of Warcraft Sirus\WTF\Account\SKATEBOARD911\SavedVariables\Auctionator.lua

:: комментарий
set PRICE_SCHEDULE=300

:: комментарий
set HISTORY_SCHEDULE=300

java -Dip=%SERVER_IP% -Dport=%SERVER_PORT% -Dauction.path="%AUCTION_PATH%" -Dschedule.price=%PRICE_SCHEDULE% -Dschedule.history=%HISTORY_SCHEDULE% -classpath target\wow-circle-auction-client.jar;target\libs\* ru.namibios.Application