# Version matrix

| Component | Project target |
|---|---|
| Minecraft Java | 26.3 |
| Java toolchain | 25 |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.167.0+26.3 |
| Fabric Loom | 1.19-SNAPSHOT |
| Mappings | Mojang Official Mappings |
| Gradle | 9.8.1 |

Do not combine these dependencies with an older Minecraft target such as 26.2. If the target version changes, update the Minecraft version, Fabric API, Loom compatibility, loader constraints, and CI configuration as one reviewed set.

The version coordinates are project targets and still require a successful build against the published artifacts before release.
