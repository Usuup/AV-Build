# ArcaneVault

An enchantment-focused Fabric mod for Minecraft Java Edition 26.3.

ArcaneVault adds custom enchantments and gameplay systems centered on Elytra movement, mining progression, defensive equipment, and equipment progression.

## Included systems

- **Tailwind** — an Elytra movement enchantment, including a rare Wandering Trader book offer.
- **Thermal Glide** — an Elytra enchantment that interacts with configured heat sources.
- **Quarry** — mining progression with a visible tool-progress indicator.
- **Preservation** — a defensive enchantment for shields.
- **Leyline** — an equipment progression and repair system with supported-item controls.

Penchant is an optional companion mod for the included data-driven progression and loot integration. It is not bundled with ArcaneVault and is not a Java compile-time dependency.

## Compatibility

| Component | Version |
|---|---|
| Minecraft Java Edition | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.167.0+26.3 |
| Gradle (build environment) | 9.9.3 |
| Optional Penchant | 0.6.2+mc26.3 |

The optional Penchant integration is data-driven. Install Penchant separately and consult its own release page and license.

## Build from source

Requirements: JDK 25 and Gradle 9.8.1.

```bash
gradle --version
python3 tools/validate_resources.py --root src/main/resources
gradle --no-daemon clean assemble
```

The mod JAR is created at:

```
build/libs/arcane-vault-2.0.0.jar
```

GitHub Actions runs the same resource validation and build, checks the packaged JAR for required and excluded files, and uploads the resulting JAR as a build artifact.

## Distribution and rights

ArcaneVault is distributed under **All Rights Reserved**. The source and compiled mod are not provided under an open-source license. No permission is granted to redistribute, modify, sublicense, or create derivative works except where the copyright holder gives separate written permission.

Third-party libraries and tools remain subject to their own licenses. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Support and security

For bugs or security concerns, use the repository's GitHub issue or private security-reporting options where available. Please do not include private server data, access tokens, or other secrets in public reports.


## Repository role

This public repository is a **build and test mirror only**. The private source of truth is [Usuup/ArcaneVault](https://github.com/Usuup/ArcaneVault).

All feature design, implementation, source fixes, and development commits must be made in the private repository first. This repository receives an audited, synchronized snapshot from the private source so CI can build and run approved tests. Do not develop features or make source-only fixes here.

Each mirror update must identify the exact upstream private commit it represents. The current audited snapshot is recorded in `UPSTREAM_SOURCE_COMMIT` and checked by both workflows. Only files required for the approved build/test workflow may be synchronized. Internal design notes, private error logs, player worlds/data, local configuration, secrets, credentials, caches, unrelated files, and unapproved test artifacts must remain out of this public repository. Test source and GameTest files may be included only when needed for approved tests and after file-by-file review.

If a build or test fails, fix the source in the private repository, synchronize the corrected snapshot here, and rerun the checks. Build, startup, automated tests, in-game testing, and multiplayer testing must be reported as separate verification states.
