#!/usr/bin/env bash
# Terminal version (no JavaFX needed).
# Optional: export JDBC_JARS=/path/sqlite-jdbc.jar:/path/slf4j-api.jar to use the SQLite database.
set -e
cd "$(dirname "$0")"
rm -rf out-cli && mkdir out-cli
javac -d out-cli $(find src/main/java -name '*.java' -not -path '*/ui/fx/*')
java -cp "out-cli:${JDBC_JARS:-}" ui.MusicWaveApp
