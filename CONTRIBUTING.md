# Contributing to Applied Synapse

Issues, forks and pull requests are welcome. These are the ground rules.

## Build

You need JDK 25. Gradle fetches the older ones itself.

```sh
./gradlew :neoforge-26.1.2:build   # the jar ends up in neoforge-26.1.2/build/libs
scripts/check                      # architecture rules, unit tests and build, for 26.1.2
scripts/check 1.20.1-fabric        # the same for another version
```

[docs/testing.md](docs/testing.md) explains the server and client tests. Run the game tests
after you touch a block, part or card, and the client tests after you touch a screen or a model.

## Where things go

| Folder | What belongs there |
|---|---|
| `core/` | logic that needs no Minecraft. No Minecraft imports |
| `common-<version>/` | Minecraft and AE2 code. No loader imports, and no client code in `src/main` |
| `neoforge-<version>/`, `forge-<version>/`, `fabric-<version>/` | registration, events, networking and the optional mod support |

26.1.2 is the main version. Make a change there first, then bring it to the others: a feature or a
fix should work the same on every version.

## What fits the mod

- It stays close to vanilla: no infinite farms, no overpowered gear, and everything costs AE energy.
- It doesn't repeat what AE2, ExtendedAE or AE2WTLib already do.
- Open an issue before you start on something big. It saves everyone a rewrite.

## Code

- Match the style of the files around yours.
- Use the AE2 API first. A mixin into AE2 is the last resort.
- Files stay under 400 lines. `scripts/archcheck.py` checks it.
- Registry ids never change once they are released.
- Support for another mod is optional and lives in one class of its own.
- New text goes in both language files, English and Spanish.

## Commits and pull requests

- One feature or fix per pull request.
- Small commits with a prefix: `feat: add ...`, `fix: keep ...`, `docs: ...`.
- AI tools are fine, see [AI.md](AI.md). No AI co-author lines on commits: the author is a
  person who understands and tested the change.
- Say how you tested it, and update `DOCUMENTATION.md` and `CHANGELOG.md` if players will notice.

For an exploit or an item duplication bug, read [SECURITY.md](SECURITY.md) first.
