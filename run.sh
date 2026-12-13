#!/bin/sh

cd "$(dirname "$0")" || exit 1
mkdir -p bin

javac -encoding UTF-8 -cp "lib/*" -d bin \
    src/nemuteks/*.java \
    src/nemuteks/jaringan/*.java \
    src/nemuteks/gui/*.java || exit 1

case "$1" in
    server)
        shift
        java -Dfile.encoding=UTF-8 -cp "bin:lib/*" nemuteks.Main --server "$@"
        ;;
    cli)
        shift
        java -Dfile.encoding=UTF-8 -cp "bin:lib/*" nemuteks.Main --cli "$@"
        ;;
    *)
        java -Dfile.encoding=UTF-8 -cp "bin:lib/*" nemuteks.Main
        ;;
esac