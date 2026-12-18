# Runs Gradle, and again after a minute when it fails, up to three times. For downloads that a busy server refused.
gradle_retry() {
  for attempt in 1 2 3; do
    ./gradlew "$@" --console=plain && return 0
    [ "$attempt" = 3 ] && return 1
    echo "::warning::Gradle failed (attempt $attempt). Trying again in a minute."
    sleep 60
  done
}
