#!/usr/bin/env sh
# Biên dịch server + test rồi chạy toàn bộ kiểm thử tích hợp.
cd "$(dirname "$0")" || exit 1
rm -rf out-test && mkdir -p out-test
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath Backend -d out-test Backend/Main.java test/ChatTest.java test/LoadTest.java || exit 1
exec java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out-test ChatTest "$@"
