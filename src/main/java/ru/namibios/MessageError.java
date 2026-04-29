package ru.namibios;

public class MessageError {

    public static final String HOST = "Не установлен параметр -Dhost";

    public static final String PORT = "Не установлен параметр -Dport";

    public static final String KEY = "Не установлен параметр -Dkey. " +
            "Ключ можно получить в личном кабинете пользователя, в разделе Настройки > Синхронизация аукциона.";

    public static final String PATH = """
                    Не установлен параметр -Dauction.path.
                    Пример: C:\\games\\Sirus\\game\\World of Warcraft Sirus\\WTF\\Account\\account_name\\SavedVariables\\Auctionator.lua
                    """;

    public static final String SCHEDULE_PRICE_DELAY = "Не установлен параметр -Dschedule.price";

    public static final String SCHEDULE_HISTORY_DELAY = "Не установлен параметр -Dschedule.history";
}
