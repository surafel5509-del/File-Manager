#!/usr/bin/env bash
#
# Gradle wrapper script (thin client).
# If the Gradle Wrapper JAR is not present, this falls back to a system `gradle`
# installation (if any) and prints setup instructions otherwise.
#

APP_NAME="Gradle"
APP_BASE_NAME=`basename "$0"`

# Resolve the directory this script lives in.
cd "`dirname "$0"`" > /dev/null 2>&1 || exit 1
APP_HOME=`pwd -P` 2>/dev/null || APP_HOME="$PWD"

# Default JVM options.
DEFAULT_JVM_OPTS="-Xmx64m"

# Locate java.
if [ -n "$JAVA_HOME" ] ; then
    JAVACMD="$JAVA_HOME/bin/java"
else
    JAVACMD="java"
fi

WRAPPER_JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [ -f "$WRAPPER_JAR" ]; then
    exec "$JAVACMD" $DEFAULT_JVM_OPTS -jar "$WRAPPER_JAR" "$@"
else
    echo "Gradle Wrapper JAR not found at $WRAPPER_JAR" >&2
    echo "Please open this project in Android Studio, which will download and set up Gradle automatically." >&2
    echo "Alternatively, install Gradle and run: gradle $@" >&2
    exit 1
fi
