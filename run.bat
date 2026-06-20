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
:: Если запускаете через лаунчер, то менять не нужно
set JAVA_HOME=..\jre\jdk-21.0.11+10-jre

:: Ваш ключ синхронизации (получить в личном кабинете)
set KEY=

:: Путь к Auctionator.lua (пример: C:\Games\Sirus\WTF\Account\ИМЯ\SavedVariables\Auctionator.lua)
set AUCTION_PATH=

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

if "%JAVA_HOME%"=="" (
    echo [ОШИБКА] Переменная JAVA_HOME не задана! Укажите путь к JRE в файле run.bat & echo. & pause >nul & exit /b 1
)

if not exist "%JAVA_HOME%\bin\java.exe" (
    echo [ОШИБКА] Java не найдена! Текущий путь: %JAVA_HOME% Убедитесь, что путь указан верно, или скачайте JDK: https://download.java.net/openjdk/jdk21/ri/openjdk-21+35_windows-x64_bin.zip & echo. & pause >nul & exit /b 1
)

if "%KEY%"=="" (
    echo [ОШИБКА] Ключ синхронизации не настроен! Получите ключ в личном кабинете: https://namibios.ru -^> Настройки -^> Синхронизация аукциона. Вставьте ключ в run.bat (переменная KEY) & echo. & pause >nul & exit /b 1
)

if "%AUCTION_PATH%"=="" (
    echo [ОШИБКА] Путь к Auctionator.lua не указан! Укажите полный путь к файлу в переменной AUCTION_PATH Пример: C:\Games\Sirus\WTF\Account\MyAccount\SavedVariables\Auctionator.lua & echo. & pause >nul & exit /b 1
)

if not exist "%AUCTION_PATH%" (
    echo [ОШИБКА] Файл Auctionator.lua не найден! Текущий путь: %AUCTION_PATH% & echo. & pause >nul & exit /b 1
)

if not exist "wow-sirus-auction-client.jar" (
    echo [ОШИБКА] Файл wow-sirus-auction-client.jar не найден! Убедитесь, что JAR-файл находится в той же папке, что и run.bat & echo. & pause >nul & exit /b 1
)

if not exist "libs" (
    echo [ОШИБКА] Папка libs не найдена! Папка libs с библиотеками должна быть рядом с run.bat & echo. & pause >nul & exit /b 1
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