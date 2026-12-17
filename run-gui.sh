#!/usr/bin/env bash
# Maven-free way to run the GUI. Set JAVAFX_LIB to the "lib" folder of a JavaFX SDK
# (download from https://openjfx.io), e.g.  export JAVAFX_LIB=/opt/javafx-sdk-21/lib
# Optional: for the SQLite database set JDBC_JARS to the sqlite-jdbc jar and slf4j-api jar, joined with ":"
#   e.g.  export JDBC_JARS=/path/sqlite-jdbc-3.45.3.0.jar:/path/slf4j-api-1.7.36.jar
# Without them the app still works and saves to a text file instead.
set -e
cd "$(dirname "$0")"
: "${JAVAFX_LIB:?Set JAVAFX_LIB to your JavaFX SDK lib folder}"
rm -rf out && mkdir out
javac --module-path "$JAVAFX_LIB" --add-modules javafx.controls -d out $(find src/main/java -name '*.java')
cp -r src/main/resources/* out/
java --module-path "$JAVAFX_LIB" --add-modules javafx.controls -cp "out:${JDBC_JARS:-}" ui.fx.Launcher "$@"
