#!/bin/sh
# Compila o necessario e executa uma das aplicacoes do projeto (Linux/macOS).
# Uso: ./executar.sh desktop|api|integrador
set -e
cd "$(dirname "$0")"

case "$1" in
  desktop)    objetivo="javafx:run" ;;
  api)        objetivo="spring-boot:run" ;;
  integrador) objetivo="exec:java" ;;
  *) echo "Uso: $0 desktop|api|integrador" >&2; exit 2 ;;
esac

echo "Preparando os modulos de que '$1' depende..."
sh ./mvnw -B -q -ntp -pl "$1" -am install -DskipTests
exec sh ./mvnw -B -ntp -pl "$1" "$objetivo"
