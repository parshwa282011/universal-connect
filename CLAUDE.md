# Universal Connect: notes for AI assistants

Client-side Minecraft mod. One Stonecutter source tree builds 10 Minecraft versions (1.21.1 → 26.3) × 2 loaders (Fabric, NeoForge). Read README.md for commands. Spec: docs/CONCEPT.md. Constraints and roadmap: docs/ANALYSIS.md.

## Rules

- `src/` must stay in the **primary node's** state (`1.21.1-neoforge`, set in build-targets.properties) when committed. If you ran `scripts/switch.sh <node>`, run `scripts/switch.sh` before finishing.
- Never hand-edit the `stonecutter active "..."` line. Use `scripts/switch.sh`.
- Code inside an inactive Stonecutter block is commented out (`/* ... */`). Don't put `/** javadoc */` or `*/` inside conditional blocks.
- Put loader/version conditionals in `platform/` (and `loader/` entrypoints). `core`, `ui`, `auth`, `notify`, `record` and `integration.*` must compile unchanged on every node.
- Never commit API client secrets or tokens. Use public-client OAuth flows (PKCE, device code).
- All network I/O happens off the render thread. Hand results back with `Minecraft.getInstance().execute(...)`.
- Dependency versions live in stonecutter.properties.toml. The version/loader matrix and branch presets live in build-targets.properties. Don't hardcode either in build scripts.

## Git / releases

- Only push to `beta`. `alpha` and `main` accept pull requests only (`beta` → `alpha` → `main`), merged with merge commits. See docs/RELEASING.md.
- Never create, move or delete version tags by hand. CI owns them, and they drive version numbering.

## Verifying changes

- Fast check on the primary node: `scripts/build.sh 1.21.1-neoforge`
- Before pushing to beta: `scripts/build.sh beta` (oldest + latest, both loaders)
- Before alpha/main: `scripts/build.sh` (all 20 nodes)
