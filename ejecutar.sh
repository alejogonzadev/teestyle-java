#!/usr/bin/env sh
# Inicia la tienda en http://localhost:8080 (compila primero si hace falta)
cd "$(dirname "$0")"
[ -d build ] || ./compilar.sh
java -Dstdout.encoding=UTF-8 -cp build co.teestyle.Main
