#!/usr/bin/env sh
# Biên dịch và chạy công cụ thử tải (tự chạy server riêng với dữ liệu tạm, không đụng data/).
# Cách dùng: ./loadtest.sh [--levels 50,100,200,400] [--seconds 20] [--rate 1] [--out loadtest_ketqua.csv]
cd "$(dirname "$0")" || exit 1
rm -rf out-loadtest && mkdir -p out-loadtest
javac --release 11 -encoding UTF-8 -Xlint:-options -sourcepath Backend -d out-loadtest Backend/Main.java test/LoadTest.java || exit 1
exec java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out-loadtest LoadTest "$@"
