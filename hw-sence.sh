#!/bin/sh
set -eu

fail() {
    echo "HW-Sence: $*" >&2
    exit 1
}

require_command() {
    command -v "$1" >/dev/null 2>&1 || fail "Install $1 and try again."
}

mode=${1:-jar}
usage="Usage: sh hw-sence.sh [jar|docker|docker-host]"
[ "$#" -le 1 ] || fail "$usage"
case "$mode" in
    jar|docker|docker-host) ;;
    -h|--help) echo "$usage"; exit 0 ;;
    *) fail "$usage" ;;
esac

port=${VAXCER_SERVER_PORT:-18029}
case "$port" in
    *[!0-9]*|0*|??????*) fail "Expected a port between 1 and 65535." ;;
esac
[ "$port" -le 65535 ] || fail "Expected a port between 1 and 65535."
require_command curl
require_command tar
if [ "$mode" != docker ]; then
    if [ -n "${JAVA_HOME:-}" ]; then PATH="$JAVA_HOME/bin:$PATH"; fi
    require_command java
    version=$(java --version | awk 'NR == 1 { print int($2) }')
    [ "${version:-0}" -ge 25 ] || fail "Java 25 or newer is required. Check JAVA_HOME."
    if [ "$mode" = jar ]; then require_command javac; fi
fi
if [ "$mode" != jar ]; then
    require_command docker
    docker info >/dev/null 2>&1 || fail "Start Docker and try again."
fi

work=$(mktemp -d "${TMPDIR:-/tmp}/hw-sence.XXXXXXXX")
container=
collector_pid=
cleanup() {
    if [ -n "$collector_pid" ]; then
        kill "$collector_pid" 2>/dev/null || true
        wait "$collector_pid" 2>/dev/null || true
    fi
    if [ -n "$container" ]; then docker rm -f "$container" >/dev/null || true; fi
    rm -rf "$work"
}
trap cleanup EXIT
trap 'exit 130' HUP INT TERM

echo "Downloading HW-Sence from main..."
curl -fsSL --retry 2 https://github.com/it-play/HW-Sence.v2/archive/refs/heads/main.tar.gz -o "$work/main.tar.gz"
mkdir "$work/source"
tar -xzf "$work/main.tar.gz" -C "$work/source" --strip-components=1
if [ "$mode" = jar ]; then
    echo "Building hw-sence.jar..."
    (cd "$work/source" && sh ./mvnw -B -ntp -q -Dmaven.test.skip=true package)
    mv -f "$work/source/target/hw-sence.jar" ./hw-sence.jar
else
    docker build -t hw-sence:main "$work/source"
fi

echo "Open http://127.0.0.1:$port/hw-sence/status after startup. Press Ctrl+C to stop."
case "$mode" in
    jar)
        cleanup
        exec java -Dvaxcer.server.host=127.0.0.1 -Dvaxcer.server.port="$port" -jar ./hw-sence.jar
        ;;
    docker)
        cleanup
        exec docker run --rm --publish "127.0.0.1:$port:18029" hw-sence:main
        ;;
    docker-host)
        # Use the exact collector built into the image. Only its snapshots are shared.
        mkdir "$work/metrics"
        container=$(docker create --publish "127.0.0.1:$port:18029" \
            --mount "type=bind,src=$work/metrics,dst=/metrics,readonly" \
            -e HW_SENCE_HOST_FILE=/metrics/status.json hw-sence:main)
        docker cp "$container:/app/hw-sence.jar" "$work/collector.jar"
        java -jar "$work/collector.jar" --collect "$work/metrics" &
        collector_pid=$!
        attempts=0
        until [ -s "$work/metrics/status.json" ]; do
            kill -0 "$collector_pid" 2>/dev/null || fail "The host collector stopped."
            [ "$attempts" -lt 30 ] || fail "Timed out waiting for host metrics."
            attempts=$((attempts + 1))
            sleep 1
        done
        docker start --attach "$container"
        ;;
esac
