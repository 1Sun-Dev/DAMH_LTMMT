#!/usr/bin/env sh
# Biên dịch và chạy server.  Cách dùng: ./run.sh [cổng]   (mặc định 8080)
cd "$(dirname "$0")" || exit 1
rm -rf out && mkdir -p out
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath src -d out src/chat/Main.java || exit 1
exec java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out chat.Main "$@"
