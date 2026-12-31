#!/bin/sh
set -eu
DIR="$(cd "$(dirname "$0")" && pwd)"
exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -jar "$DIR/gradle/wrapper/gradle-wrapper.jar" "$@"
