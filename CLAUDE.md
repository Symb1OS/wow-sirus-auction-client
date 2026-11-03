# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A headless Windows client that periodically reads the `Auctionator.lua` SavedVariables file produced by the Auctionator WoW addon and POSTs its raw bytes to the namibios.ru auction-analytics backend. Distributed to end users as a zip containing the jar, `libs/`, `run.bat`, and `README.txt`. There are no tests and no test framework configured.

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

All configuration is passed as `-D` system properties; there is no config file or env-var path. `run.bat` is the launcher and doubles as the user-facing configuration surface (users edit `JAVA_HOME`, `KEY`, `AUCTION_PATH` in place). The equivalent raw invocation:

```bash
java -Dhost=namibios.ru -Dport=443 -Dkey=<key> -Dauction.path="C:\...\Auctionator.lua" \
     -Dschedule.price=300 -Dschedule.history=300 \
     -classpath wow-sirus-auction-client.jar;libs\* ru.namibios.Application
```

`run.bat` validates every variable and file existence before launching, with Russian-language error messages. Logs go to console and `logs/application.log` (logback); `ru.namibios` is set to DEBUG, root to INFO.

## Architecture

Flow: `Application.main` → `Config.getInstance().print()` → `FilterChain` gate → two scheduled tasks on a 2-thread `ScheduledExecutorService` → `SynchronizationTask` → `HttpService`.

- **`Config`** — eager singleton read from system properties at class-init time. Every property is required; a missing one logs a `MessageError` constant and throws. Because it is a singleton and the constructor throws, a misconfigured run dies before any scheduling. `MessageError` holds the Russian user-facing strings (the only i18n surface).
- **`FilterChain` / `Filter`** — pre-flight gate; `Application` returns early if `isBlock()`. The only implementation is `ConnectionValidator`, which does a raw `Socket` connect to `host:port` (443) as a liveness check.
- **`SynchronizationTask`** — one instance per sync stream (`price`, `posting history`). Both read the *same* `auction.path` file; the difference is only which `Processor` method reference is invoked. Reads the whole file into a byte array on every tick. Treats HTTP 200 **and 409** as success (409 = already-synced duplicate). Catches all exceptions so the fixed-rate schedule never dies — a failing sync is logged and retried on the next tick.
- **`Processor`** — functional interface `(HttpService, byte[]) -> Integer`; the scheduling wiring uses `HttpService::uploadPrice` / `HttpService::uploadHistory` method references rather than subclasses. Add a new sync stream by adding a URL constant + method in `HttpService` and another `scheduleAtFixedRate` call.
- **`HttpService`** — a fresh `java.net.http.HttpClient` is built and closed per request. POSTs `application/octet-stream` to `https://{host}:{port}/synchronization/{price|history}` with the key in a `Key` header and the client's timezone in `Zone-Id` / `Zone-Offset` headers (the server interprets scan timestamps using these). Returns the status code, or `null` on transport failure.

Both tasks are registered with initial delay 0, so price and history upload the same file concurrently on startup and then at their own intervals (`schedule.price` / `schedule.history`, seconds).

## Conventions

- Java 21 (text blocks used in `MessageError`), Lombok `@Slf4j` / `@Getter` / `@AllArgsConstructor`, no other frameworks — the only runtime deps are slf4j-api and logback.
- User-facing output (console errors, `run.bat`) is Russian; code identifiers and log messages are English.
- `application.properties` at the repo root is empty and unused — do not add config there.
