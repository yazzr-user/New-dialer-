#!/bin/sh
# Lightweight Gradle launcher hint for environments without pre-generated gradle-wrapper.jar.
# GitHub Actions uses gradle/actions/setup-gradle@v4 directly, or run `gradle wrapper` locally.
if command -v gradle >/dev/null 2>&1; then
  exec gradle "$@"
else
  echo "Gradle is not installed in this environment. Install Gradle 8.7 + JDK 17 + Android SDK or run the GitHub Actions workflow (.github/workflows/build-apk.yml)." >&2
  exit 127
fi
