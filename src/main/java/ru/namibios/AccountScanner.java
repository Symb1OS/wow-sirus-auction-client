package ru.namibios;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Locates the auction file inside a World of Warcraft installation.
 *
 * The user only points at the game folder; the rest of the path is fixed:
 * {@code WTF\Account\<account>\SavedVariables\Auctionator.lua}.
 */
@Slf4j
public class AccountScanner {

    public static final String WTF_DIR = "WTF";
    public static final String ACCOUNT_DIR = "Account";
    public static final String SAVED_VARIABLES_DIR = "SavedVariables";
    public static final String AUCTION_FILE = "Auctionator.lua";

    /** A game folder together with the name of one account inside it. */
    public record GameAccount(String gamePath, String account) { }

    /**
     * What a folder turned out to hold, gathered in one look at the disk: whether it is a game folder at
     * all (it holds {@code WTF\Account}) and which accounts inside already have a scan. The window reads
     * the folder once into this and hands it to {@link Config}, so the settings can be checked on every
     * committed edit - on the event dispatch thread, while the user types - without touching the disk.
     */
    public record FolderScan(boolean hasAccountDirectory, List<String> accounts) {

        /** No accounts, because the folder is not a game folder or none has been looked at yet. */
        public static final FolderScan EMPTY = new FolderScan(false, List.of());
    }

    private AccountScanner() {
    }

    /**
     * Resolves the folder the user picked to the game folder, meaning the one holding
     * {@code WTF\Account}. Any level of the installation is accepted - the game folder itself,
     * {@code WTF} or {@code Account} - by walking up until the layout is recognised.
     */
    public static Path toGameFolder(Path chosen) {
        if (chosen == null) {
            return null;
        }

        for (Path candidate = chosen; candidate != null; candidate = candidate.getParent()) {
            if (Files.isDirectory(candidate.resolve(WTF_DIR).resolve(ACCOUNT_DIR))) {
                return candidate;
            }
        }

        return chosen;
    }

    public static Path accountDirectory(Path gameFolder) {
        return gameFolder == null ? null : gameFolder.resolve(WTF_DIR).resolve(ACCOUNT_DIR);
    }

    /** The auction file of the given account, or null while the settings do not identify one. */
    public static Path auctionFile(Path gameFolder, String account) {
        if (gameFolder == null || account == null || account.isBlank()) {
            return null;
        }

        return auctionFileIn(accountDirectory(gameFolder).resolve(account));
    }

    /**
     * Reads the folder the user pointed at once: walks up to the game folder (any level of the
     * installation is accepted) and lists the accounts that already hold a scan. The two facts travel
     * together, so the window can fill the account list and validate the settings from the same look.
     */
    public static FolderScan scan(Path chosen) {
        Path accountDir = accountDirectory(toGameFolder(chosen));
        if (accountDir == null || !Files.isDirectory(accountDir)) {
            return FolderScan.EMPTY;
        }

        return new FolderScan(true, listAccounts(accountDir));
    }

    /**
     * The accounts inside the account directory that already hold the auction file, sorted by name.
     * Accounts without it are left out: the addon is either not installed there or no scan has been
     * made yet. The directory is known to exist - {@link #scan(Path)} checked that.
     */
    private static List<String> listAccounts(Path accountDir) {
        try (Stream<Path> entries = Files.list(accountDir)) {
            return entries
                    .filter(Files::isDirectory)
                    .filter(account -> Files.isRegularFile(auctionFileIn(account)))
                    .map(account -> account.getFileName().toString())
                    .sorted()
                    .toList();
        } catch (IOException e) {
            log.error("Cannot list the accounts in {}", accountDir, e);
            return List.of();
        }
    }

    /**
     * Derives the game folder and the account from a full path to the auction file - the form the
     * settings used before they moved to the game folder. Empty when the path has another shape.
     */
    public static Optional<GameAccount> fromAuctionFile(Path auctionFile) {
        Path savedVariables = auctionFile == null ? null : auctionFile.getParent();
        Path account = savedVariables == null ? null : savedVariables.getParent();
        Path accountDir = account == null ? null : account.getParent();
        Path wtf = accountDir == null ? null : accountDir.getParent();
        Path gameFolder = wtf == null ? null : wtf.getParent();

        if (gameFolder == null || !isNamed(accountDir, ACCOUNT_DIR) || !isNamed(wtf, WTF_DIR)) {
            return Optional.empty();
        }

        return Optional.of(new GameAccount(gameFolder.toString(), account.getFileName().toString()));
    }

    /** Parses a user-supplied path, returning null when it cannot be parsed at all. */
    public static Path parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return Paths.get(value.trim());
        } catch (InvalidPathException e) {
            log.warn("Not a valid path: {}", value);
            return null;
        }
    }

    private static Path auctionFileIn(Path accountDir) {
        return accountDir.resolve(SAVED_VARIABLES_DIR).resolve(AUCTION_FILE);
    }

    private static boolean isNamed(Path path, String name) {
        return path != null && path.getFileName() != null
                && name.equalsIgnoreCase(path.getFileName().toString());
    }
}
