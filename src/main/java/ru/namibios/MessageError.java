package ru.namibios;

public class MessageError {

    public static final String KEY = "Не заполнен ключ синхронизации. " +
            "Ключ можно получить в личном кабинете пользователя, в разделе Настройки > Синхронизация аукциона.";

    public static final String GAME_PATH =
            "Не указана папка игры. Выберите папку, в которой установлена World of Warcraft Sirus.";

    public static final String GAME_PATH_INVALID = """
            В выбранной папке нет каталога WTF\\Account, поэтому найти аккаунты не удалось.
            Укажите папку игры, например: C:\\games\\Sirus\\game\\World of Warcraft Sirus
            Выбранная папка: """;

    public static final String NO_ACCOUNTS = """
            Ни в одном аккаунте не найден файл Auctionator.lua.
            Проверьте, что аддон Auctionator установлен и в игре сделан хотя бы один скан аукциона.
            Папка игры: """;

    public static final String ACCOUNT = "Выберите аккаунт из списка.";

    public static final String AUCTION_FILE_MISSING =
            "В выбранном аккаунте нет файла Auctionator.lua: ";

    public static final String SCHEDULE_PRICE_DELAY = "Интервал синхронизации цен задайте целым числом больше нуля.";

    public static final String SCHEDULE_HISTORY_DELAY = "Интервал синхронизации лотов задайте целым числом больше нуля.";

    public static final String CONFIG_INCOMPLETE = "Синхронизация не запущена: заполните настройки в окне программы.";

    public static final String CONNECTION_FAILED =
            "Нет соединения с сервером. Нажмите «Синхронизация» для повторной попытки.";

    public static final String CONFIG_SAVED = "Настройки сохранены.";

    public static final String SETTINGS_APPLIED_ON_EDIT =
            "Настройки сохраняются автоматически через секунду после того, как вы перестали менять поле.";

    public static final String FIRST_SYNC_MANUAL =
            "Первая синхронизация выполняется по кнопке «Синхронизация», после неё данные отправляются автоматически по расписанию.";

    public static final String SCHEDULE_STARTED =
            "Автосинхронизация включена: дальше данные отправляются по расписанию";

    public static final String CONFIG_SAVE_FAILED =
            "Не удалось сохранить настройки. Проверьте права на запись в домашний каталог.";

    public static final String SYNC_STARTED = "Запущена синхронизация..";

    public static final String SYNC_SUCCESS = "синхронизация прошла успешно";

    public static final String SYNC_SUCCESS_UPDATED = "синхронизация прошла успешно, обновлено записей: %d";

    public static final String SYNC_SUCCESS_NO_CHANGES =
            "синхронизация прошла успешно, данные не изменились, файл принят";

    public static final String SYNC_SCAN_TIME = "; скан от %s UTC";

    public static final String SYNC_SCAN_STALE = "; скан старый, сделайте новый в Auctionator и /reload";

    /** Server answered 409: the uploaded Auctionator.lua was already synchronized. */
    public static final String SYNC_DUPLICATE =
            "Такой файл уже синхронизирован. Чтобы обновить данные, сделайте скан аукциона через "
                    + "Auctionator, а затем релог (/reload) в игре.";

    public static final String SYNC_FAILURE_PREFIX = "ошибка: ";

    public static final String SYNC_FAILED = "ошибка синхронизации, подробности в logs\\application.log";

    public static final String AUCTION_FILE_NOT_FOUND = "файл Auctionator.lua не найден";

    public static final String SERVER_STATUS = "сервер вернул код ";

    public static final String NO_SERVER_RESPONSE = "нет ответа от сервера";

    public static final String INVALID_KEY =
            "Ключ синхронизации недействителен. Скопируйте актуальный ключ в личном кабинете "
                    + "(Настройки > Синхронизация аукциона) и вставьте его в поле «Ключ синхронизации» — "
                    + "новые настройки применяются автоматически.";

    public static final String TARIFF_FORBIDDEN =
            "Синхронизация доступна только на тарифах PREMIUM и PRO. "
                    + "Оформите подписку на сайте — следующая попытка пройдёт по расписанию.";

    public static final String RATE_LIMITED =
            "Сервер отклонил загрузку: слишком частые попытки. "
                    + "Следующая попытка пройдёт по расписанию.";
}
