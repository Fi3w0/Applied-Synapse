# shellcheck shell=bash disable=SC2034
# Everything the release scripts and workflows need to know about this mod. Sourced, never run.

# true also publishes to Modrinth (needs the MODRINTH_TOKEN secret). GitHub and CurseForge do not
# depend on it.
PUBLISH_MODRINTH="false"
# Modrinth project id or slug. Modrinth publishing refuses to run while this is empty.
MODRINTH_PROJECT="applied-synapse"
# CurseForge project id (a number). CurseForge is skipped while this is empty.
CURSEFORGE_PROJECT="1918880"
# Where the mod runs, as CurseForge tags: "Server", "Client" or "Client Server".
CURSEFORGE_ENVIRONMENT="Client Server"
# release, beta or alpha. Anything but release is also a GitHub pre-release.
RELEASE_TYPE="release"
# Name used in release and version titles.
DISPLAY_NAME="Applied Synapse"
# gradle.properties key that holds the mod version (the single version source).
VERSION_KEY="mod_version"
# Kotlin on Modrinth: none, fabric-only or external. This mod is Java.
KOTLIN_RUNTIME="none"
# true declares LuckPerms as an optional Modrinth dependency.
OPTIONAL_LUCKPERMS="false"

# Every released jar, newest Minecraft first: "<module> <modrinth loader> <minecraft version>".
TARGETS=(
  "neoforge-26.4.1 neoforge 26.4.1"
  "neoforge-26.3 neoforge 26.3"
  "neoforge-26.2 neoforge 26.2"
  "neoforge-26.1.2 neoforge 26.1.2"
  "neoforge-1.21.1 neoforge 1.21.1"
  "fabric-1.20.1 fabric 1.20.1"
  "forge-1.20.1 forge 1.20.1"
  "fabric-1.19.2 fabric 1.19.2"
  "forge-1.19.2 forge 1.19.2"
)

# Path of the built jar of <module> for mod version <version>.
jar_path() {
  local module="$1"
  echo "$1/build/libs/applied-synapse-$module-$2.jar"
}
