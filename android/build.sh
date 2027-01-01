#!/usr/bin/env bash
# Build GMtrack in this VM.
# Gradle runs in the client JVM (no daemon): direct TCP to a daemon is blocked here,
# so JVM args must match org.gradle.jvmargs and the instrumentation agent must be present.
set -euo pipefail
cd "$(dirname "$0")"
TOOLCHAINS="${TOOLCHAINS:-$HOME/workspace/toolchains}"
export JAVA_HOME="${JAVA_HOME:-$TOOLCHAINS/jdk21}"
export ANDROID_HOME="${ANDROID_HOME:-$TOOLCHAINS/android-sdk}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-$TOOLCHAINS/gradle-home}"
GRADLE_HOME="${GRADLE_HOME:-$TOOLCHAINS/gradle-9.9.4}"
exec env -u http_proxy -u https_proxy -u HTTP_PROXY -u HTTPS_PROXY -u ALL_PROXY -u all_proxy \
  "$JAVA_HOME/bin/java" -Xmx2048m -Dfile.encoding=UTF-8 -Djdk.http.auth.tunneling.disabledSchemes= -Djdk.http.auth.proxying.disabledSchemes= \
  -javaagent:"$GRADLE_HOME/lib/agents/gradle-instrumentation-agent-9.9.4.jar" \
  -cp "$GRADLE_HOME/lib/*:$GRADLE_HOME/lib/plugins/*" \
  org.gradle.launcher.GradleMain --no-daemon --offline "$@"
