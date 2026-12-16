# Shared helpers for the build scripts. Sourced, not run.

ROOT=${0:A:h:h}
APP_ID=$(sed -n 's/^ *applicationId = "\(.*\)"/\1/p' "$ROOT/app/build.gradle.kts")
VERSION=$(sed -n 's/^ *versionName = "\(.*\)"/\1/p' "$ROOT/app/build.gradle.kts")
BUILD_TOOLS_VERSION=$(sed -n 's/^ *buildToolsVersion = "\(.*\)"/\1/p' "$ROOT/app/build.gradle.kts")
# Signing material lives outside the repo, one folder per app. Override with SIGNING_DIR.
SIGNING=${SIGNING_DIR:-$HOME/.config/$APP_ID-signing}

# JDK 21 for Gradle and keytool: RELEASE_JAVA_HOME, else Homebrew's openjdk@21, else java_home.
if [[ -n ${RELEASE_JAVA_HOME:-} ]]; then
  export JAVA_HOME=$RELEASE_JAVA_HOME
elif [[ -d /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ]]; then
  export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
elif /usr/libexec/java_home -v 21 >/dev/null 2>&1; then
  export JAVA_HOME=$(/usr/libexec/java_home -v 21)
fi

sdk_dir() {
  local d
  d=$(sed -n 's/^sdk.dir=//p' "$ROOT/local.properties" 2>/dev/null || true)
  echo "${d:-${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}}"
}
