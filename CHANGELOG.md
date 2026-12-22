# Changelog

All notable changes to this project are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project aims to follow
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed
- The mod builds again for 1.21.9 to 1.21.11, where `CharacterEvent` still takes the modifiers.

### Fixed (`0.2.2-lato.7`)
- `use_entity` refuses beyond the player's own range (3 blocks in survival) instead of the server's
  lag margin (6). Grim rejected those far clicks (Reach) and the NPC menu did not open.

### Added (`0.2.2-lato.6`)
- `vision.describeScene` lists the entities around the player (`entities`, with `entityRadius`,
  `entityFilter` and `maxEntities`) and gives the UUID of the one under the crosshair. On a remote
  server nothing gave a UUID before, so `use_entity` could not be used there.

### Fixed (`0.2.2-lato.6`)
- Looking and walking turn the shorter way round. Yaw jumped from 179 to -179, a 358 degree turn for
  the server, which Grim flagged (AimModulo360). Reported yaw stays between -180 and 180.

### Added (`0.2.2-lato.5`)
- `hud.read` (`hud_read`): sidebar, boss bars, action bar, title and subtitle as plain text.
- MCP tools `connection_status`, `connection_join` and `connection_disconnect`; the status now
  carries the message of the disconnected screen (`disconnectMessage`).
- The harness joins the configured server by itself when the client is outside any world, once and
  without retry; `--no-join` turns it off.

### Fixed (`0.2.2-lato.5`, ported from upstream 1.0.2)
- `use_entity` turns the player to the middle of the entity, waits until the rotation is sent and
  clicks the spot the look meets, so plugin NPCs react. Out of reach, it fails instead of clicking.
- `use_item` acts on the entity or block under the crosshair like a right-click, and names it.

### Changed
- `connection.join` re-reads `allowedJoinAddresses` from the config file when the requested
  address is not in the startup list, so an address added while the game runs can be joined without
  restarting Minecraft. Only that list is reloaded; host, port, token and permission flags keep their
  startup values (`0.2.2-lato.4`).

## [0.2.1] - 2026-07-30

### Fixed
- The bot's per-tick input driver forced movement key state every client tick, even when idle,
  permanently overriding the player's own WASD/jump/sneak/sprint input once the mod started
  ticking. Keys are now only forced while a movement command or navigation is active, and
  released back to the keyboard once it stops.

### Added
- A production-ready project icon for Fabric metadata, Modrinth, and GitHub presentation.
- Repository community files and a canonical Modrinth listing guide.

### Changed
- Project links now point to the canonical `Etoryx/mcpfabric` repository.
- GitHub Actions are pinned to immutable commit SHAs and release publishing fails closed when the
  Modrinth token is unavailable.
- The MCP server lockfile version now matches the package version.
- The MCP SDK and vulnerable transitive packages were updated; `npm audit` reports zero known
  vulnerabilities.

### Security
- The bridge bearer token is no longer printed to logs; read it from
  `config/mcpfabric.config.json`.

## [0.2.0] - 2026-06-19

### Added
- **Multi-version support** via [Stonecutter](https://stonecutter.kikugie.dev/): the mod now builds
  for Minecraft 1.21.1–1.21.11 and the 26.x line (26.1.x, 26.2) from a single source tree.
  Per-version jars are produced as `mcpfabric-<modVersion>+<mcVersion>.jar`.
- `./gradlew chiseledBuild` to build every supported version; per-version configuration lives in
  `versions/<mcVersion>/gradle.properties`.
- GitHub Actions CI building all versions and type-checking the MCP server.
- Automated releases: pushing a `v*` tag builds every supported version, publishes them to Modrinth
  (one version per Minecraft release), and creates a GitHub Release with all jars attached.
- `CONTRIBUTING.md`, `SECURITY.md`, `docs/RELEASING.md`, issue/PR templates, Dependabot config.

### Changed
- Build upgraded to Fabric Loom 1.17.x and Gradle 9.5.x.
- README is now in English.

## [0.1.0]

- Initial single-version (Minecraft 1.21.8) release: Fabric mod with an embedded HTTP bridge and a
  TypeScript MCP server exposing ~50 tools for full read & control of Minecraft.
