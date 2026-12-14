#!/usr/bin/env sh
# Ejecuta las pruebas unitarias y de aceptación
cd "$(dirname "$0")"
./compilar.sh && java -Dstdout.encoding=UTF-8 -cp build co.teestyle.EjecutarPruebas
