#!/usr/bin/env sh
# Simplified Gradle wrapper script for Unix-like systems.
DIR="$(cd "$(dirname "$0")" && pwd)"
exec "$DIR/gradle/wrapper/gradle-wrapper" "$@"
