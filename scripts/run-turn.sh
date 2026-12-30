# Sourced by the scripts that start games side by side: turn <game folder>.
# Gradle writes a game's arguments to one file per kind of run, so the next game may only start
# once this one has read them, which is when its log appears. The turn passes on by itself then,
# or when the script that took it ends without a game.
# Without flock (macOS) there are no turns: start one game at a time there.
turn() {
    rm -f "$1/logs/latest.log"
    command -v flock >/dev/null || return 0
    mkdir -p "$1"
    exec 9>"$repo/${module:-neoforge-26.1.2}/run/.turn"
    flock 9
    (
        tries=0
        while [ ! -s "$1/logs/latest.log" ] && [ "$tries" -lt 480 ] && kill -0 $$ 2>/dev/null; do
            sleep 0.5
            tries=$((tries + 1))
        done
    ) >/dev/null 2>&1 &
    exec 9>&-
}
