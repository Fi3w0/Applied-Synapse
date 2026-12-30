# Optional first argument shared by the build and test runners.
target=26.1.2
case ${1:-} in
    26.4.1|26.3|26.2|26.1.2|1.21.1|1.20.1|1.20.1-fabric|1.19.2|1.19.2-fabric) target=$1; shift ;;
    [0-9]*.[0-9]*) echo "Unknown Minecraft version $1" >&2; exit 2 ;;
esac
# The Gradle project of that version.
case $target in
    1.20.1|1.19.2) module=forge-$target ;;
    *-fabric) module=fabric-${target%-fabric} ;;
    *) module=neoforge-$target ;;
esac
