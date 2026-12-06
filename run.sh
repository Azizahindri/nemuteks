#!/bin/sh
# Kompilasi lalu jalankan NemuTeks (Linux / macOS)
#   sh run.sh             -> aplikasi (GUI)
#   sh run.sh cli [...]   -> versi konsol
#   sh run.sh server [port] -> Server Komunitas
cd "$(dirname "$0")"
mkdir -p bin
javac -encoding UTF-8 -cp "lib/*" -d bin src/nemuteks/*.java src/nemuteks/jaringan/*.java src/nemuteks/gui/*.java \
  || { echo "Kompilasi gagal. Pastikan JDK sudah terpasang."; exit 1; }
case "$1" in
  cli)    shift; java -Dfile.encoding=UTF-8 -cp "bin:lib/*" nemuteks.Main --cli "$@" ;;
  server) shift; java -Dfile.encoding=UTF-8 -cp "bin:lib/*" nemuteks.Main --server "$@" ;;
  *)      java -Dfile.encoding=UTF-8 -cp "bin:lib/*" nemuteks.Main ;;
esac
