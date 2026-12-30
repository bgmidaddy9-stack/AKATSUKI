#!/usr/bin/env bash
set -euo pipefail

# Appcircle requires the Gradle Wrapper in the Android project.
# The repository currently contains Gradle Kotlin build files but no wrapper,
# so generate the wrapper on the clean Appcircle runner before the Android Build step.

PROJECT_DIR="${AC_REPOSITORY_DIR:-$(pwd)}/android-client"
GRADLE_VERSION="8.9"
DIST_ZIP="/tmp/gradle-${GRADLE_VERSION}-bin.zip"
DIST_DIR="/tmp/gradle-${GRADLE_VERSION}"

if [[ ! -d "$PROJECT_DIR" ]]; then
  echo "Android project directory not found: $PROJECT_DIR" >&2
  exit 1
fi

curl --fail --location --retry 3 --retry-delay 2 \
  "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip" \
  --output "$DIST_ZIP"
unzip -q -o "$DIST_ZIP" -d /tmp

cd "$PROJECT_DIR"
"$DIST_DIR/bin/gradle" --no-daemon wrapper \
  --gradle-version "$GRADLE_VERSION" \
  --distribution-type bin
chmod +x ./gradlew

echo "Gradle Wrapper generated successfully:"
./gradlew --version
