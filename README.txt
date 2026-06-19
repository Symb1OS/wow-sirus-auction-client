========================================
  WoW Sirus Auction Client
  Клиент синхронизации аукциона для Sirus
  https://namibios.ru
========================================

📌 БЫСТРЫЙ СТАРТ

1. Скачайте и распакуйте архив в любую папку

2. Установите Java (если ещё нет):
   Скачайте JDK 21 по ссылке:
   https://download.java.net/openjdk/jdk21/ri/openjdk-21+35_windows-x64_bin.zip
   Распакуйте архив в папку ..\jre\ (рядом с клиентом)

3. Получите ключ синхронизации:
   - Зарегистрируйтесь на https://namibios.ru
   - Личный кабинет → Настройки → Синхронизация аукциона
   - Нажмите «Сгенерировать ключ» и скопируйте его

4. Отредактируйте файл run.bat (блокнотом или любым редактором):
   - Вставьте ваш ключ вместо KEY=
   - Укажите путь к Auctionator.lua вместо AUCTION_PATH=

   Пример: AUCTION_PATH=C:\Games\Sirus\WTF\Account\ВАШ_АККАУНТ\SavedVariables\Auctionator.lua

5. Запустите run.bat

========================================
📁 ПРИМЕР НАСТРОЙКИ run.bat
========================================

set JAVA_HOME=..\jre\jdk-21.0.11+10-jre
set KEY=a1b2c3d4-e5f6-7890-abcd-ef1234567890
set AUCTION_PATH=C:\Games\Sirus\WTF\Account\ВашАккаунт\SavedVariables\Auctionator.lua