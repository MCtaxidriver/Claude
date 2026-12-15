# Shared helpers for Block City build scripts. Source it, don't run it.
GAME_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export ANDROID_HOME="${ANDROID_HOME:-/opt/android-sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"

if [ ! -f "$GAME_DIR/local.properties" ]; then
    echo "sdk.dir=$ANDROID_HOME" > "$GAME_DIR/local.properties"
fi

# Prefer the system Gradle (no download needed); fall back to the wrapper.
if [ -n "${GRADLE:-}" ]; then
    :
elif [ -x /opt/gradle/bin/gradle ]; then
    GRADLE=/opt/gradle/bin/gradle
elif command -v gradle >/dev/null 2>&1; then
    GRADLE="$(command -v gradle)"
else
    GRADLE="$GAME_DIR/gradlew"
fi

# Runs gradle in the game dir. Builds from several agents/scripts are serialized with flock
# so they don't fight over build/ outputs or spawn many 3 GB daemons at once.
gradle_locked() {
    mkdir -p "$GAME_DIR/.gradle"
    (
        cd "$GAME_DIR"
        exec 9>"$GAME_DIR/.gradle/blockcity-build.lock"
        if ! flock -n 9; then
            echo "[build] another Block City build is running, waiting for it..." >&2
            flock -w "${BLOCKCITY_LOCK_TIMEOUT:-1200}" 9 || { echo "[build] lock timeout" >&2; exit 98; }
        fi
        "$GRADLE" --console=plain --warning-mode=summary "$@" 2> >(grep -v '^Picked up ' >&2)
    )
}
