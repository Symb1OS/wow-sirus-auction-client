package ru.namibios;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

/**
 * Immutable client settings.
 *
 * The user points at the game folder rather than at the auction file; the account is picked from the
 * ones found inside it (see {@link AccountScanner}). The settings live in the user home directory
 * instead of the installation directory, because the launcher deletes and re-extracts the whole
 * application directory on every update.
 *
 * Values are compared by equality: the settings are saved automatically on every committed field
 * edit, and an unchanged window must not rewrite the file or restart the schedule.
 */
@Slf4j
@Getter
@EqualsAndHashCode
public class Config {

    public static final Path CONFIG_DIR = Paths.get(System.getProperty("user.home"), ".wow-circle-auction");
    public static final Path CONFIG_FILE = CONFIG_DIR.resolve("config.properties");

    public static final String DEFAULT_HOST = "namibios.ru";
    public static final int DEFAULT_PORT = 443;
    public static final long DEFAULT_SCHEDULE_DELAY = 300L;

    static final String KEY_HOST = "host";
    static final String KEY_PORT = "port";
    static final String KEY_KEY = "key";
    static final String KEY_GAME_PATH = "game.path";
    static final String KEY_ACCOUNT = "account";
    static final String KEY_SCHEDULE_PRICE = "schedule.price";
    static final String KEY_SCHEDULE_HISTORY = "schedule.history";

    /** Written by the versions that stored the full path to Auctionator.lua; read only, never saved. */
    static final String KEY_LEGACY_AUCTION_PATH = "auction.path";

    /**
     * The names read from the -D properties when the settings file does not exist yet. The legacy
     * key belongs here as well: a client configured before the settings file existed must be able to
     * hand its auction file path over to the migration below, otherwise the migration never runs.
     */
    private static final List<String> SEEDED_KEYS = List.of(
            KEY_HOST, KEY_PORT, KEY_KEY, KEY_GAME_PATH, KEY_ACCOUNT, KEY_SCHEDULE_PRICE, KEY_SCHEDULE_HISTORY,
            KEY_LEGACY_AUCTION_PATH);

    private static volatile Config instance = defaults();

    private final String host;
    private final Integer port;
    private final String key;
    private final String gamePath;
    private final String account;
    private final Long schedulePriceDelay;
    private final Long scheduleHistoryDelay;

    private Config(String host, Integer port, String key, String gamePath, String account,
                   Long schedulePriceDelay, Long scheduleHistoryDelay) {
        this.host = host;
        this.port = port;
        this.key = key;
        this.gamePath = gamePath;
        this.account = account;
        this.schedulePriceDelay = schedulePriceDelay;
        this.scheduleHistoryDelay = scheduleHistoryDelay;
    }

    public static Config defaults() {
        return new Config(DEFAULT_HOST, DEFAULT_PORT, "", "", "", DEFAULT_SCHEDULE_DELAY, DEFAULT_SCHEDULE_DELAY);
    }

    public static Config getInstance() {
        return instance;
    }

    public static void setInstance(Config config) {
        instance = config;
    }

    /**
     * Reads the settings from the given file. When the file is absent, the values are seeded from
     * the -D system properties (the configuration surface used before the GUI) and from defaults.
     */
    public static Config load(Path file) {
        Properties properties = readProperties(file);

        String gamePath = text(properties.getProperty(KEY_GAME_PATH), "");
        String account = text(properties.getProperty(KEY_ACCOUNT), "");

        if (gamePath.isEmpty()) {
            Optional<AccountScanner.GameAccount> legacy = AccountScanner.fromAuctionFile(
                    AccountScanner.parse(properties.getProperty(KEY_LEGACY_AUCTION_PATH)));
            if (legacy.isPresent()) {
                gamePath = legacy.get().gamePath();
                account = legacy.get().account();
                log.info("Settings migrated from the stored auction file path: game folder {}, account {}",
                        gamePath, account);
            }
        }

        return new Config(
                text(properties.getProperty(KEY_HOST), DEFAULT_HOST),
                parsePort(properties.getProperty(KEY_PORT)),
                text(properties.getProperty(KEY_KEY), ""),
                gamePath,
                account,
                readDelay(properties.getProperty(KEY_SCHEDULE_PRICE)),
                readDelay(properties.getProperty(KEY_SCHEDULE_HISTORY)));
    }

    /**
     * Returns a copy of these settings with the values entered in the client window. A schedule that
     * is not a positive number stays null and is reported by {@link #validate}.
     */
    public Config withUserSettings(String newKey, String newGamePath, String newAccount,
                                   String priceSchedule, String historySchedule) {
        return new Config(host, port,
                text(newKey, ""),
                normalizeGameFolder(newGamePath),
                text(newAccount, ""),
                parseDelay(priceSchedule),
                parseDelay(historySchedule));
    }

    /** The auction file these settings point at, or null while they do not identify one. */
    public Path auctionFile() {
        return AccountScanner.auctionFile(AccountScanner.parse(gamePath), account);
    }

    /**
     * Everything that stops these settings from being used, in Russian, in the order the window shows
     * the fields.
     *
     * The accounts and the verdict on the folder come from {@code scan} - the window's last look at the
     * very folder these settings point at - because this runs on the event dispatch thread on every
     * committed edit and must not read the file system itself.
     */
    public List<String> validate(AccountScanner.FolderScan scan) {
        return problems(scan).stream().map(Problem::message).toList();
    }

    /**
     * The problems that must also stop the settings file from being written: the key and the intervals,
     * without which nothing can be synchronised. A wrong game folder or a not-yet-chosen account is
     * deliberately not among them - {@code Application.save} writes the file whenever this is empty, so
     * that a key typed while the folder was unavailable is not lost.
     */
    public List<String> errorsBlockingSave(AccountScanner.FolderScan scan) {
        return problems(scan).stream().filter(Problem::blocksSave).map(Problem::message).toList();
    }

    /** One problem with the settings; {@code blocksSave} says whether it also stops them being written. */
    private record Problem(String message, boolean blocksSave) {
    }

    /** The rules behind both lists, stated once so the two views can never drift apart. */
    private List<Problem> problems(AccountScanner.FolderScan scan) {
        List<Problem> problems = new ArrayList<>();

        if (key.isBlank()) {
            problems.add(new Problem(MessageError.KEY, true));
        }

        if (gamePath.isBlank()) {
            problems.add(new Problem(MessageError.GAME_PATH, false));
        } else if (!scan.hasAccountDirectory()) {
            problems.add(new Problem(MessageError.GAME_PATH_INVALID + gamePath, false));
        } else if (scan.accounts().isEmpty()) {
            problems.add(new Problem(MessageError.NO_ACCOUNTS + gamePath, false));
        } else if (account.isBlank()) {
            problems.add(new Problem(MessageError.ACCOUNT, false));
        } else if (scan.accounts().stream().noneMatch(name -> name.equalsIgnoreCase(account))) {
            problems.add(new Problem(MessageError.AUCTION_FILE_MISSING + account, false));
        }

        if (schedulePriceDelay == null || schedulePriceDelay <= 0) {
            problems.add(new Problem(MessageError.SCHEDULE_PRICE_DELAY, true));
        }

        if (scheduleHistoryDelay == null || scheduleHistoryDelay <= 0) {
            problems.add(new Problem(MessageError.SCHEDULE_HISTORY_DELAY, true));
        }

        return List.copyOf(problems);
    }

    public void save(Path file) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Properties properties = new Properties();
        properties.setProperty(KEY_HOST, host);
        properties.setProperty(KEY_PORT, String.valueOf(port));
        properties.setProperty(KEY_KEY, key);
        properties.setProperty(KEY_GAME_PATH, gamePath);
        properties.setProperty(KEY_ACCOUNT, account);
        properties.setProperty(KEY_SCHEDULE_PRICE, String.valueOf(delayOrDefault(schedulePriceDelay)));
        properties.setProperty(KEY_SCHEDULE_HISTORY, String.valueOf(delayOrDefault(scheduleHistoryDelay)));

        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            properties.store(writer, "WoW Circle Auction Client settings");
        }
    }

    public void print() {
        log.info("host: {}", host);
        log.info("port: {}", port);
        log.info("key: {}", key.isBlank() ? "not installed" : "installed");
        log.info("game folder: {}", gamePath);
        log.info("account: {}", account);
        log.info("auction file: {}", auctionFile());
        log.info("schedulePriceDelay: {} seconds", schedulePriceDelay);
        log.info("scheduleHistoryDelay: {} seconds", scheduleHistoryDelay);
        log.info("settings file: {}", CONFIG_FILE.toAbsolutePath());
    }

    /**
     * Reduces whatever the user picked to the game folder, so that choosing the game folder, its
     * {@code WTF} or its {@code Account} directory all end up meaning the same thing.
     */
    private static String normalizeGameFolder(String value) {
        Path gameFolder = AccountScanner.toGameFolder(AccountScanner.parse(value));
        return gameFolder == null ? "" : gameFolder.toString();
    }

    /**
     * Settings are read and written as UTF-8 so that Cyrillic folder and account names survive the
     * round trip; the default Properties charset is ISO-8859-1.
     *
     * A file that cannot be parsed is not fatal: the settings that were read before the bad line are
     * kept and the rest falls back to defaults, because a client that refuses to start leaves the
     * user with nothing to fix the file with. Properties.load signals a malformed {@code \\uxxxx}
     * escape - which is what a hand-edited Windows path such as {@code C:\\users\\...} looks like -
     * with an unchecked IllegalArgumentException, so catching IOException alone misses it.
     */
    private static Properties readProperties(Path file) {
        Properties properties = new Properties();

        if (Files.isRegularFile(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException | IllegalArgumentException e) {
                log.error("Cannot read settings from {}, falling back to defaults: {}",
                        file.toAbsolutePath(), e.toString());
            }
            return properties;
        }

        log.info("Settings file {} not found, seeding from system properties", file.toAbsolutePath());
        for (String name : SEEDED_KEYS) {
            String value = System.getProperty(name);
            if (value != null && !value.isBlank()) {
                properties.setProperty(name, value);
            }
        }
        return properties;
    }

    private static String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static Integer parsePort(String value) {
        Long port = parseDelay(value);
        if (port == null || port < 1 || port > 65535) {
            return DEFAULT_PORT;
        }
        return port.intValue();
    }

    /** An absent delay falls back to the default; a malformed one stays null and fails validation. */
    private static Long readDelay(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_SCHEDULE_DELAY;
        }
        return parseDelay(value);
    }

    private static Long parseDelay(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * The interval to schedule with: the default replaces a delay that never got a value, which is what
     * a schedule left blank in the window ends up as. Stated once here - the scheduler asks for it too,
     * so that a changed default cannot be applied by the settings file and missed by the schedule.
     */
    static long delayOrDefault(Long value) {
        return value == null ? DEFAULT_SCHEDULE_DELAY : value;
    }
}
