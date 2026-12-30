# PrettyMap-EvergreenWarpsAddon

Native **PrettyMap** module add-on for **EvergreenWarps** — drops directly into `/plugins/PrettyMap/modules/` (replacing `prettymap-playerwarps`).

## Features
- Native `SimplePluginModule<PrettyMapPlugin>` with `module-manifest.yml` (`reloadable: true` — works with `/prettymap reload`).
- Automatically creates and loads `/plugins/PrettyMap/settings/modules/evergreenwarps.yml`.
- Cross-classloader bridge to `EvergreenWarps` (works out of the box inside `/plugins/PrettyMap/modules/` without modifying `PrettyMap`'s `paper-plugin.yml`).
- Custom Evergreen green (`#48ab76`) and gold sponsor (`#FEC300`) PNG pin icons registered via `PrettyMapApi#addIcon`.
- Instant marker updates on `EvergreenWarpCreateEvent` & `EvergreenWarpRemoveEvent`, plus periodic refresh (default 30s) for visits, monthly visits, ratings, descriptions, and sponsors.
- Rich Markdown popups showing description, owner, category, star rating, monthly & total visits, favourites, created date, sponsor badge, and `/w <name>`.

## Installation
1. Remove `plugins/PrettyMap/modules/prettymap-playerwarps-*.jar`.
2. Drop `PrettyMap-EvergreenWarpsAddon-1.0.0.jar` into `plugins/PrettyMap/modules/`.
3. Restart or run `/prettymap reload`.

## Building Locally
Zero external JAR downloads needed (compile-only PrettyMap API stubs live in `src/stubs/java` and are excluded from the output JAR):

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-26.jdk/Contents/Home gradle build
```

Output JAR: `build/libs/PrettyMap-EvergreenWarpsAddon-1.0.0.jar`
