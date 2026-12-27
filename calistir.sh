#!/bin/sh
# macOS ve Linux: derler ve başlatır
cd "$(dirname "$0")" || exit 1
mkdir -p out
javac --release 17 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/teknikservis/Uygulama.java || exit 1
exec java -cp "out:src/main/resources:lib/*" teknikservis.Uygulama
