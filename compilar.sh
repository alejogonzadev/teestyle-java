#!/usr/bin/env sh
# Compila el código fuente (principal y pruebas) en la carpeta build/
set -e
cd "$(dirname "$0")"
rm -rf build
find src -name "*.java" > build-fuentes.txt
javac -encoding UTF-8 -d build @build-fuentes.txt
rm build-fuentes.txt
echo "Compilación terminada: clases en build/"
