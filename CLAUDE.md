# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A Windows client with a Swing UI that periodically reads the `Auctionator.lua` SavedVariables file produced by the Auctionator WoW addon and POSTs its raw bytes to the namibios.ru auction-analytics backend. Distributed to end users as a zip containing the jar, `libs/`, `run.bat`, and `README.txt`. The only tests are JUnit 5 tests for `Config` (`ConfigTest`).

## Build

```bash
mvn clean package
```

This produces the full distribution directory `target/wow-sirus-auction-client/` (jar + `libs/` + `run.bat` + `README.txt`) and the zip `target/wow-sirus-auction-client.zip`. Relevant plugin wiring in `pom.xml`:

- `maven-jar-plugin` writes the jar to `target/wow-sirus-auction-client` (not `target/`).
- `maven-dependency-plugin` copies runtime deps into `target/wow-sirus-auction-client/libs`.
- `maven-resources-plugin` copies `run.bat` and `README.txt` from the repo root into the distribution at `generate-sources` phase — so **edits to `run.bat` are build inputs, not just a local dev script**.
- `maven-assembly-plugin` zips the distribution per `src/main/assembly/zip.xml`.

## Run

`run.bat` is the entry point. It **derives** `JAVA_HOME` rather than naming one: it accepts `..\jre\bin\java.exe` or exactly one `..\jre\*\bin\java.exe`, so the version-stamped folder name the launcher unpacks (`jdk-21.0.11+10-jre` today) is irrelevant and a future JRE build needs no coordinated edit. Zero matches and two-or-more matches both abort with a Russian message — guessing which Java to use is worse than stopping. It then checks the jar and `libs/` and starts the client:

```bash
java -classpath wow-sirus-auction-client.jar;libs\* ru.namibios.Application
```

**Settings are no longer passed as `-D` properties.** They live in `%USERPROFILE%\.wow-circle-auction\config.properties` (UTF-8; keys `host`, `port`, `key`, `game.path`, `account`, `schedule.price`, `schedule.history`), written by the client window and read by `Config.load`. The home-directory location is load-bearing: the launcher deletes `application/data/` on every update, so a settings file inside the install directory would be wiped. The legacy `-D` properties are consulted **only** to seed the file the first time it is created, and the legacy `auction.path` key **only** to migrate an installation that stored the full path to `Auctionator.lua`.

Logs go to console and `logs/application.log` (logback); `ru.namibios` is set to DEBUG, root to INFO.

## Architecture

Flow: `Application.main` (composition root) → `Config.load` → `MainFrame` → `SchedulerManager` → `SynchronizationTask` → `HttpService`, with every attempt reported back as a `SyncOutcome`.

- **`Config`** — an **immutable** settings snapshot behind a swappable static holder (`getInstance()` / `setInstance()`), replacing the old throwing eager singleton. `load(Path)` reads the properties file, seeds from `-D` when the file is absent, migrates the legacy `auction.path` into a game folder + account, and applies defaults; `withUserSettings(...)` returns a new copy built from the window's fields; `auctionFile()` resolves the game folder and account into the `Auctionator.lua` path, or returns null while they are incomplete; `validate()` returns a `List<String>` of Russian messages instead of throwing, so a misconfigured client opens its window and shows the problems rather than dying at startup. Values are read/written as **UTF-8** (not the Properties default ISO-8859-1) so Cyrillic folder and account names survive the round trip. The stored folder is always normalised by `AccountScanner.toGameFolder`, so the game folder, its `WTF` and its `Account` directory all mean the same thing.
- **`AccountScanner`** — knows the layout `<game>\WTF\Account\<account>\SavedVariables\Auctionator.lua`. `toGameFolder` walks up from whatever folder the user picked until it finds `WTF\Account`; `findAccounts` lists the accounts that already hold the auction file (accounts without it are skipped — the addon is not installed or no scan was made), sorted; `fromAuctionFile` recovers game folder + account from the legacy full path. Every path in the project goes through it — do not inline `WTF\Account` joins elsewhere.
- **`MainFrame`** — the Swing window: a `GridBagLayout` settings panel with a «Обзор..» folder chooser, a wrapping monospaced status log, a «Синхронизация» button and an inline error area. «Обзор..» picks a **directory** (any level of the installation), the account is a `JComboBox` rebuilt by `refreshAccounts` on browse and when the folder field loses focus, and the first account is auto-selected — so a blank account always means the list itself was empty. It is a passive view — `setSaveAction` / `setSyncAction` are wired by `Application`, and `setSyncEnabled` is how `Application` greys out the manual synchronization button once the schedule is armed. Every public method is safe from any thread and marshals onto the event dispatch thread via `SwingUtilities.invokeLater`; the log is trimmed to the last 500 logical lines and wraps instead of scrolling horizontally. It implements `SyncStatusListener`, so a scheduler thread never touches Swing directly. A failed sync is repeated in the red error area as well as in the scrolling log, and the next successful sync clears it; `showConfigErrors` resets the same `syncErrorVisible` flag, so a settings error is never cleared by a sync. The area is 4 rows tall because the messages wrap. Padding around the buttons and the error area comes from an explicit `EmptyBorder` in `buildButtonsPanel` — `BorderLayout`'s `hgap`/`vgap` only separate its regions and never surround them, so without it the SOUTH panel sits flush against the window edge.
- **`SchedulerManager`** — owns the `ScheduledExecutorService`. `start(config)` stops and restarts it, which is how a changed interval is applied (no app restart needed); it is called from `Application.synchronize` on the first manual synchronization and from `Application.save` only when `isRunning()` is already true. `syncNow()` runs both streams once **on the live executor** and drops the request when there is none, because the button is disabled outside a running schedule; there is no temporary pool and no queueing. Registered as a shutdown hook.
- **`SynchronizationTask`** — one instance per sync stream (`price`, `posting history`). Both read the *same* auction file of the selected account; the difference is only which `Processor` method reference is invoked. The file is resolved through `Config.auctionFile()` on **every run**, so a changed setting takes effect without a restart. Reads the whole file into a byte array on every tick. Treats HTTP 200 **and 409** as success (409 = already-synced duplicate). 401, 403 and 429 are translated into actionable Russian messages (`INVALID_KEY`, `TARIFF_FORBIDDEN`, `RATE_LIMITED`) matching the backend's `SyncProcessingService`; any other status stays `SERVER_STATUS + code`. Catches all exceptions so the fixed-rate schedule never dies — a failing sync is logged, reported as a failed `SyncOutcome`, and retried on the next tick.
- **`SyncOutcome` / `SyncStatusListener`** — a record (`name`, `success`, `status`, `message`, `at`) and a functional listener. `SynchronizationTask` builds the outcome, `MainFrame` formats it. A listener that throws is logged and swallowed so the view can never break the schedule.
- **`Processor`** — functional interface `(HttpService, byte[]) -> Integer`; the scheduling wiring uses `HttpService::uploadPrice` / `HttpService::uploadHistory` method references rather than subclasses. Add a new sync stream by adding a URL constant + method in `HttpService` and another stream in `SchedulerManager`.
- **`FilterChain` / `Filter`** — pre-flight gate checked **once** at startup. The only implementation is `ConnectionValidator`, which does a raw `Socket` connect to `host:port` (443) as a liveness check. If it blocks, the scheduler is not started and the window says so in Russian — but the user can still press «Синхронизация» to try anyway.
- **`HttpService`** — a fresh `java.net.http.HttpClient` is built and closed per request. POSTs `application/octet-stream` to `https://{host}:{port}/synchronization/{price|history}` with the key in a `Key` header and the client's timezone in `Zone-Id` / `Zone-Offset` headers (the server interprets scan timestamps using these). Returns the status code, or `null` on transport failure.

Nothing is sent at startup: the client only validates the settings and checks connectivity, then tells the user that the first synchronization is theirs to trigger. «Синхронизация» is a **one-time** action — it sends immediately, arms the schedule and then disables itself for the rest of the session, so a second round of tasks can never be queued; the check is `SchedulerManager.isRunning()` (in `Application.synchronize`) with `MainFrame.setSyncEnabled(false)` as the UI half of the same guard. Validation runs before the button is disabled, so a failed validation leaves it pressable and the user can fix the settings and try again. After that both streams upload at their own intervals (`schedule.price` / `schedule.history`, seconds). The streams are registered with an initial delay equal to their interval, so arming or restarting the schedule never sends anything by itself; a changed interval applies only to a schedule that is already running, and saving never starts one. A rejected key does **not** stop the schedule: the user fixes the key and presses «Сохранить», which restarts the running schedule with the new config, and the next tick succeeds. Closing the window exits the JVM (`EXIT_ON_CLOSE`), which runs the shutdown hook.

`MessageError` holds the Russian user-facing strings (the only i18n surface).

## Conventions

- Java 25 (text blocks used in `MessageError`), Lombok `@Slf4j` / `@Getter`, no other frameworks — the only runtime deps are slf4j-api and logback, plus JUnit 5 in test scope.
- User-facing output (window labels, status log, console errors, `run.bat`) is Russian; code identifiers and log messages are English. Put Russian strings in `MessageError`.
- `Config` is immutable: never add setters. Change settings by building a new instance (`withUserSettings`) and publishing it with `Config.setInstance`.
- Tests: `mvn test` runs `ConfigTest` (settings load/save/validate). The Swing UI, the scheduler and `HttpService` are not unit tested — verify them by building and by a manual smoke run.
- `run.bat` **must keep CRLF line endings.** Written LF-only it still looks fine in an editor, but `cmd` misparses it after `chcp 65001`: fragments of the Cyrillic lines (`'ерсий'`, `'есь'`) get executed as commands and Java is never launched. Verified by A/B on identical bytes — CRLF works, LF does not. This matters because the zip ships the working-tree bytes verbatim (the resource copy sets no `filtering`), so a build from an LF checkout produces a broken client. `core.autocrlf` is `true` here, which is why the committed blob is LF while a Windows checkout is CRLF.
- `application.properties` at the repo root is empty and unused — do not add config there.
- Both this project and the launcher target Java 25, while the machine's default `JAVA_HOME` may be 21 — set `JAVA_HOME` to a JDK 25 (e.g. `~/.jdks/corretto-25.0.3`) before running Maven.
