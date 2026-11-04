package ru.namibios;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {

    private static final String ACCOUNT = "ACCOUNT_1";

    @TempDir
    Path tempDir;

    @Test
    void load_returnsDefaults_whenFileDoesNotExist() {
        Config config = Config.load(configFile());

        assertEquals(Config.DEFAULT_HOST, config.getHost());
        assertEquals(Config.DEFAULT_PORT, config.getPort().intValue());
        assertEquals("", config.getKey());
        assertEquals("", config.getGamePath());
        assertEquals("", config.getAccount());
        assertEquals(Config.DEFAULT_SCHEDULE_DELAY, config.getSchedulePriceDelay());
        assertEquals(Config.DEFAULT_SCHEDULE_DELAY, config.getScheduleHistoryDelay());
    }

    @Test
    void saveAndLoad_roundTripsCyrillicFolderAndAccount() throws IOException {
        Path gameFolder = gameFolder("ВАШ_АККАУНТ");
        Path file = configFile();
        Config original = Config.defaults().withUserSettings(
                "synthetic-key", gameFolder.toString(), "ВАШ_АККАУНТ", "120", "60");

        original.save(file);
        Config restored = Config.load(file);

        assertEquals(original.getKey(), restored.getKey());
        assertEquals(gameFolder.toString(), restored.getGamePath());
        assertEquals("ВАШ_АККАУНТ", restored.getAccount());
        assertEquals(120L, restored.getSchedulePriceDelay());
        assertEquals(60L, restored.getScheduleHistoryDelay());
    }

    @Test
    void save_createsMissingParentDirectories() throws IOException {
        Path file = tempDir.resolve("nested").resolve("deeper").resolve("config.properties");

        Config.defaults().save(file);

        assertTrue(Files.isRegularFile(file));
    }

    @Test
    void load_seedsFromSystemProperties_whenFileDoesNotExist() {
        System.setProperty(Config.KEY_KEY, "seeded-key");
        try {
            assertEquals("seeded-key", Config.load(configFile()).getKey());
        } finally {
            System.clearProperty(Config.KEY_KEY);
        }
    }

    @Test
    void load_prefersFileOverSystemProperties_whenFileExists() throws IOException {
        Path file = configFile();
        Config.defaults().withUserSettings("key-from-file", "", "", "300", "300").save(file);

        System.setProperty(Config.KEY_KEY, "key-from-system");
        try {
            assertEquals("key-from-file", Config.load(file).getKey());
        } finally {
            System.clearProperty(Config.KEY_KEY);
        }
    }

    @Test
    void load_seedsTheLegacyAuctionFilePathFromSystemProperties_whenFileDoesNotExist() {
        // A client installed before the settings file existed was pointed at the auction file with
        // -Dauction.path; that value must reach the migration, or such an installation loses its
        // settings on the first run of the new version.
        Path legacyFile = tempDir.resolve("Sirus").resolve("WTF").resolve("Account")
                .resolve(ACCOUNT).resolve("SavedVariables").resolve("Auctionator.lua");
        System.setProperty(Config.KEY_LEGACY_AUCTION_PATH, legacyFile.toString());
        try {
            Config config = Config.load(configFile());

            assertEquals(tempDir.resolve("Sirus").toString(), config.getGamePath());
            assertEquals(ACCOUNT, config.getAccount());
        } finally {
            System.clearProperty(Config.KEY_LEGACY_AUCTION_PATH);
        }
    }

    @Test
    void load_fallsBackToDefaults_whenTheFileHoldsAMalformedEscape() throws IOException {
        // Properties.load rejects an incomplete unicode escape - which is what a plain Windows path
        // in a hand-edited file looks like - with an unchecked IllegalArgumentException. Catching
        // only IOException would let it kill the client instead of opening it on the defaults.
        Path file = configFile();
        Files.writeString(file, "key=C:\\users\\Sirus\\game", StandardCharsets.UTF_8);

        Config config = Config.load(file);

        assertEquals(Config.DEFAULT_HOST, config.getHost());
        assertEquals(Config.DEFAULT_PORT, config.getPort().intValue());
        assertEquals("", config.getKey());
        assertEquals("", config.getGamePath());
    }

    @Test
    void load_migratesLegacyAuctionFilePath() throws IOException {
        Path legacyFile = tempDir.resolve("Sirus").resolve("WTF").resolve("Account")
                .resolve(ACCOUNT).resolve("SavedVariables").resolve("Auctionator.lua");
        Path file = configFile();
        writeProperties(file, "auction.path", legacyFile.toString());

        Config config = Config.load(file);

        assertEquals(tempDir.resolve("Sirus").toString(), config.getGamePath());
        assertEquals(ACCOUNT, config.getAccount());
    }

    @Test
    void load_ignoresLegacyPathOfAnotherShape() throws IOException {
        Path file = configFile();
        writeProperties(file, "auction.path", tempDir.resolve("samples").resolve("Auctionator.lua").toString());

        Config config = Config.load(file);

        assertEquals("", config.getGamePath());
        assertEquals("", config.getAccount());
    }

    @Test
    void withUserSettings_trimsValues() {
        Config config = Config.defaults().withUserSettings("  key  ", "  C:\\nowhere  ", "  acc  ", "300", "300");

        assertEquals("key", config.getKey());
        assertEquals("C:\\nowhere", config.getGamePath());
        assertEquals("acc", config.getAccount());
    }

    @Test
    void withUserSettings_reducesAnyLevelOfTheInstallationToTheGameFolder() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);

        assertEquals(gameFolder.toString(), settingsFor(gameFolder).getGamePath());
        assertEquals(gameFolder.toString(), settingsFor(gameFolder.resolve("WTF")).getGamePath());
        assertEquals(gameFolder.toString(), settingsFor(gameFolder.resolve("WTF").resolve("Account")).getGamePath());
    }

    @Test
    void withUserSettings_keepsHostAndPort() {
        Config config = Config.load(configFile()).withUserSettings("key", "", "", "300", "300");

        assertEquals(Config.DEFAULT_HOST, config.getHost());
        assertEquals(Config.DEFAULT_PORT, config.getPort().intValue());
    }

    @Test
    void load_fallsBackToDefaultPort_whenPortIsMalformed() throws IOException {
        Path file = configFile();
        Files.writeString(file, "port=not-a-number");

        assertEquals(Config.DEFAULT_PORT, Config.load(file).getPort().intValue());
    }

    @Test
    void auctionFile_resolvesTheRelativePath() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);
        Config config = Config.defaults().withUserSettings("key", gameFolder.toString(), ACCOUNT, "300", "300");

        Path expected = gameFolder.resolve("WTF").resolve("Account")
                .resolve(ACCOUNT).resolve("SavedVariables").resolve("Auctionator.lua");

        assertEquals(expected, config.auctionFile());
    }

    @Test
    void auctionFile_isNull_whenTheAccountIsNotChosen() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);
        Config config = Config.defaults().withUserSettings("key", gameFolder.toString(), "", "300", "300");

        assertNull(config.auctionFile());
    }

    @Test
    void scan_returnsOnlyAccountsHoldingTheAuctionFile() throws IOException {
        Path gameFolder = gameFolder("BETA", "ALPHA");
        Files.createDirectories(gameFolder.resolve("WTF").resolve("Account").resolve("EMPTY"));

        assertEquals(List.of("ALPHA", "BETA"), AccountScanner.scan(gameFolder).accounts());
    }

    @Test
    void scan_reportsThatTheFolderIsNotAGameFolder() {
        AccountScanner.FolderScan scan = AccountScanner.scan(tempDir.resolve("not-a-game"));

        assertFalse(scan.hasAccountDirectory());
        assertTrue(scan.accounts().isEmpty());
    }

    @Test
    void scan_reportsAGameFolderWithoutAnyScan() throws IOException {
        AccountScanner.FolderScan scan = AccountScanner.scan(gameFolder());

        assertTrue(scan.hasAccountDirectory());
        assertTrue(scan.accounts().isEmpty());
    }

    @Test
    void validate_reportsMissingKeyAndGameFolder() {
        List<String> errors = Config.defaults().validate(AccountScanner.FolderScan.EMPTY);

        assertTrue(errors.contains(MessageError.KEY));
        assertTrue(errors.contains(MessageError.GAME_PATH));
    }

    @Test
    void validate_reportsFolderWithoutWtfAccount() {
        Config config = Config.defaults().withUserSettings(
                "key", tempDir.resolve("not-a-game").toString(), "", "300", "300");

        List<String> errors = validate(config);

        assertFalse(errors.contains(MessageError.GAME_PATH));
        assertTrue(errors.stream().anyMatch(error -> error.startsWith(MessageError.GAME_PATH_INVALID)));
    }

    @Test
    void validate_reportsGameFolderWithoutAnyScan() throws IOException {
        Path gameFolder = gameFolder();
        Config config = Config.defaults().withUserSettings("key", gameFolder.toString(), "", "300", "300");

        List<String> errors = validate(config);

        assertTrue(errors.stream().anyMatch(error -> error.startsWith(MessageError.NO_ACCOUNTS)));
    }

    @Test
    void validate_reportsMissingAccountSelection() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);
        Config config = Config.defaults().withUserSettings("key", gameFolder.toString(), "", "300", "300");

        assertTrue(validate(config).contains(MessageError.ACCOUNT));
    }

    @Test
    void validate_reportsAccountWithoutTheAuctionFile() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);
        Config config = Config.defaults().withUserSettings("key", gameFolder.toString(), "OTHER", "300", "300");

        List<String> errors = validate(config);

        assertTrue(errors.stream().anyMatch(error -> error.startsWith(MessageError.AUCTION_FILE_MISSING)));
    }

    @Test
    void validate_reportsNonNumericSchedule() {
        Config config = Config.defaults().withUserSettings("key", "", "", "abc", "300");

        List<String> errors = validate(config);

        assertTrue(errors.contains(MessageError.SCHEDULE_PRICE_DELAY));
        assertFalse(errors.contains(MessageError.SCHEDULE_HISTORY_DELAY));
    }

    @Test
    void validate_reportsNonPositiveSchedules() {
        Config config = Config.defaults().withUserSettings("key", "", "", "0", "-5");

        List<String> errors = validate(config);

        assertTrue(errors.contains(MessageError.SCHEDULE_PRICE_DELAY));
        assertTrue(errors.contains(MessageError.SCHEDULE_HISTORY_DELAY));
    }

    @Test
    void validate_passes_forCompleteConfiguration() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);
        Config config = Config.defaults().withUserSettings("key", gameFolder.toString(), ACCOUNT, "300", "300");

        assertTrue(validate(config).isEmpty());
    }

    @Test
    void validate_trustsTheScanInsteadOfReadingTheFolderItself() {
        // The settings are checked on every committed edit, on the event dispatch thread, so they must
        // not read the folder: the scan handed to them is the only thing they go by. The folder here
        // does not exist at all, and the settings must still come out complete.
        Path removedFolder = tempDir.resolve("removed").resolve("Sirus");
        Config config = Config.defaults().withUserSettings("key", removedFolder.toString(), ACCOUNT, "300", "300");

        assertTrue(config.validate(new AccountScanner.FolderScan(true, List.of(ACCOUNT))).isEmpty());
    }

    @Test
    void errorsBlockingSave_keepsTheKeyAndTheIntervalsButNotTheGameFolder() {
        Config config = Config.defaults().withUserSettings(
                "", tempDir.resolve("not-a-game").toString(), "", "abc", "300");

        List<String> errors = validate(config);
        List<String> blockers = config.errorsBlockingSave(scanOf(config));

        assertTrue(errors.contains(MessageError.KEY));
        assertTrue(errors.stream().anyMatch(error -> error.startsWith(MessageError.GAME_PATH_INVALID)));
        assertEquals(List.of(MessageError.KEY, MessageError.SCHEDULE_PRICE_DELAY), blockers);
    }

    @Test
    void errorsBlockingSave_leavesTheKeyThroughWhileTheGameFolderIsUnavailable() {
        // What the split is for: the key pasted while the folder is unavailable must still reach the
        // settings file, because Application.save writes the file whenever nothing blocks the write.
        Config config = Config.defaults().withUserSettings(
                "fresh-key", tempDir.resolve("not-a-game").toString(), "", "300", "300");

        assertFalse(validate(config).isEmpty());
        assertTrue(config.errorsBlockingSave(scanOf(config)).isEmpty());
    }

    @Test
    void equals_comparesTheValuesNotTheIdentity() throws IOException {
        Path gameFolder = gameFolder(ACCOUNT);

        Config edited = Config.defaults().withUserSettings("key", gameFolder.toString(), ACCOUNT, "300", "300");
        Config sameValues = Config.defaults().withUserSettings("key", gameFolder.toString(), ACCOUNT, "300", "300");
        Config otherInterval = Config.defaults().withUserSettings("key", gameFolder.toString(), ACCOUNT, "600", "300");

        assertEquals(sameValues, edited);
        assertNotEquals(otherInterval, edited);
    }

    /** Builds a game folder holding an auction file for each of the given accounts. */
    private Path gameFolder(String... accounts) throws IOException {
        Path accountDir = tempDir.resolve("Sirus").resolve("WTF").resolve("Account");
        Files.createDirectories(accountDir);

        for (String account : accounts) {
            Path auctionFile = accountDir.resolve(account)
                    .resolve("SavedVariables").resolve("Auctionator.lua");
            Files.createDirectories(auctionFile.getParent());
            Files.writeString(auctionFile, "AuctionatorDB = {}");
        }

        return tempDir.resolve("Sirus");
    }

    /** The settings checked the way the window checks them: against the same look at the folder. */
    private List<String> validate(Config config) {
        return config.validate(scanOf(config));
    }

    /** The window's look at the folder these settings point at, taken from the disk. */
    private AccountScanner.FolderScan scanOf(Config config) {
        return AccountScanner.scan(AccountScanner.parse(config.getGamePath()));
    }

    private Config settingsFor(Path chosenFolder) {
        return Config.defaults().withUserSettings("key", chosenFolder.toString(), "", "300", "300");
    }

    private void writeProperties(Path file, String key, String value) throws IOException {
        Properties properties = new Properties();
        properties.setProperty(key, value);

        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            properties.store(writer, null);
        }
    }

    private Path configFile() {
        return tempDir.resolve("config.properties");
    }
}
