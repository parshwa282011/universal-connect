# Branches, versions and releases

## Flow

```
feature work ──push──▶ beta ──PR──▶ alpha ──PR──▶ main
                         │            │             │
                 GitHub pre-release   │      GitHub release
                  (4 jars)    GitHub pre-release   (20 jars)
                                  (20 jars)
                                      │             │
                                      └── scripts/publish.sh ──▶ Modrinth + CurseForge
```

- **beta**: everyday work and small features. The only branch you push to directly. Not meant for players.
- **alpha**: minor changes and bug fixes, tested with players. Changes arrive only by pull request from `beta`.
- **main**: big releases. Changes arrive only by pull request from `alpha`.

Branch rules (GitHub rulesets, no bypass, so they apply to the owner too):

| Rule | main | alpha | beta |
|---|---|---|---|
| Direct pushes | ❌ blocked (PR only) | ❌ blocked (PR only) | ✅ allowed |
| Allowed PR source | `alpha` only | `beta` only | any |
| Required checks | `CI result`, `Branch flow` | `CI result`, `Branch flow` | — |
| Merge method | merge commit only | merge commit only | — |
| Force-push / delete | ❌ | ❌ | ❌ |

Merge commits keep `beta`, `alpha` and `main` sharing history, so the next promotion PR never conflicts. Squash and rebase merges are disabled for that reason.

## Version numbers: `MAIN.ALPHA.BETA`

Every push to one of the three branches creates a GitHub release. The number is computed from existing release tags by [scripts/version.sh](../scripts/version.sh):

| Push to | Bumps | Example sequence | Release / tag / in-game version |
|---|---|---|---|
| beta | 3rd number | 0.0.1, 0.0.2, 0.0.3 | `beta-0.0.3-1a2b3c4` (pre-release) |
| alpha | 2nd, resets 3rd | 0.1.0 | `alpha-0.1.0-9f8e7d6` (pre-release) |
| beta | 3rd | 0.1.1 | `beta-0.1.1-...` |
| main | 1st, resets 2nd + 3rd | 1.0.0 | `1.0.0` (latest release) |
| beta | 3rd | 1.0.1 | `beta-1.0.1-...` |

- The suffix is the 7-character commit hash. Main releases carry no prefix or hash.
- Jar names add the loader and Minecraft node, for example `universalconnect-fabric-alpha-0.1.0-9f8e7d6+1.21.1.jar`.
- A commit that already has a release tag is never released twice, so re-running a workflow is safe.
- If a push's CI never ran, open Actions → CI → Run workflow, pick the branch and tick **release**. That releases the branch head exactly as a push would.
- If several pushes land on the same branch while a release is still building, GitHub keeps only the newest queued run. The commits in between are built into that release but don't get one of their own.

## Publishing to Modrinth and CurseForge

Only **alpha** and **main** releases are published. Beta stays on GitHub.

| GitHub release | Platform version | Platform release type |
|---|---|---|
| `1.0.0` | `1.0.0` | release |
| `alpha-0.2.0-1a2b3c4` | `alpha-0.2.0` | alpha |

The **same jars** that GitHub built and released are uploaded. Nothing is rebuilt.

```bash
scripts/publish.sh --list                    # recent releases
scripts/publish.sh --dry-run                 # newest alpha/main release, upload nothing
scripts/publish.sh                           # newest alpha/main release, both platforms
scripts/publish.sh 1.0.0                     # a specific release
scripts/publish.sh --only modrinth alpha-0.2.0-1a2b3c4
```

`publish.sh` triggers the **Publish** workflow on GitHub and follows its log. You can also start it from the Actions tab → Publish → Run workflow.

### One-time setup

1. Create the projects on [Modrinth](https://modrinth.com/dashboard/projects) and [CurseForge](https://authors.curseforge.com/). Mark them client-side only.
2. Create tokens:
   - Modrinth: Settings → PATs, with scope *Create versions*.
   - CurseForge: <https://authors-old.curseforge.com/account/api-tokens>.
3. Add them to the GitHub repo:
   ```bash
   gh secret set MODRINTH_TOKEN
   gh secret set CURSEFORGE_TOKEN
   gh variable set MODRINTH_PROJECT_ID --body <modrinth project id or slug>
   gh variable set CURSEFORGE_PROJECT_ID --body <numeric curseforge project id>
   ```
4. Do a test run: `scripts/publish.sh --dry-run`.

Each jar is uploaded with:

- the game versions listed in `mod.mc_releases` for its node in [stonecutter.properties.toml](../stonecutter.properties.toml)
- loaders: Fabric jars are tagged Fabric and Quilt
- a required dependency on Fabric API for Fabric jars
- the GitHub release notes as its changelog
