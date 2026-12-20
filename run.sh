#!/usr/bin/env sh
# Linux entry point for the WoW Circle Auction client.
# The launcher extracts the application into application/data/ and runs this
# script from there, so the JRE (../jre) and libs/ are resolved relative to it.

set -eu

JAVA_BIN=""
if [ -x ../jre/bin/java ]; then
    JAVA_BIN=../jre/bin/java
else
    # The JRE may be unpacked as ../jre/<distro>/bin/java.
    for candidate in ../jre/*/bin/java; do
        if [ -x "$candidate" ]; then
            JAVA_BIN="$candidate"
            break
        fi
    done
fi

if [ -z "$JAVA_BIN" ]; then
    echo "[ОШИБКА] Java не найдена. Распакуйте JRE в папку ../jre рядом с клиентом." >&2
    exit 1
fi

JAR="wow-sirus-auction-client.jar"
if [ ! -f "$JAR" ]; then
    echo "[ОШИБКА] Файл $JAR не найден рядом с run.sh." >&2
    exit 1
fi
if [ ! -d libs ]; then
    echo "[ОШИБКА] Папка libs не найдена рядом с run.sh." >&2
    exit 1
fi

exec "$JAVA_BIN" -classpath "$JAR:libs/*" ru.namibios.Application "$@"
