# vh-addon-dev

Gradle plugin for Vault Hunters 3rd Edition (**both regular VH3 and VH3 Remastered**) addon development.

## Main Tasks (`vh-addon-dev` group)

- `updateVaultConfigs`
  - Fetches configs from a remote modpack zip (cached under `~/.gradle/caches/vh-addon-dev/` and extracted with Zip Slip protection + filtered to `config/**` and optional `defaultconfigs/**`), **or** directly from a local Prism instance root / `.minecraft` directory / local `.zip` via `localConfigSource` (`-Pvhaddon.localConfigSource=...`; relative paths resolve against `projectDir`).
  - Removes modded items/enchantments/loot entries not present in standalone dev environments across both **regular VH3** and **VH3 Remastered (22.0.3+)**:
    - `vault_altar/vault_altar_ingredients.json` (`LEVELS`, optional `EXOTIC_LEVELS`, `items`, `tags`, `exclude`)
    - `shop_pedestal.json` (plus optional `omega_shop_pedestal.json` / `spooky_shop_pedestal.json`, with empty-pool protection)
    - `quest/quests.json`, `quest/sky_quests.json`, and `lang/*/quest/(quests|sky_quests).json`
    - `gear_enchantment.json` (`costs` keys and cost items)
    - `paxel.json` (`PULVERIZING_MAP` and `TIER_VALUES`)
    - `spirit.json` (`itemCost` and currency fallback)
    - `antiques.json` (`reward.results`)
    - `tool/pulverizing.json`
    - `gen/*/loot_tables/*.json` (e.g. `enigma_chest_0.json`)
  - Cleanly replaces `<dest>/config/the_vault` when `cleanDestinationVaultConfigs = true` (default) so stale files from older VH versions do not linger (note: manual edits inside `<dest>/config/the_vault` are replaced on update; set `cleanDestinationVaultConfigs = false` to merge instead).
  - For safety, `configDestinations` and `moddedConfigDestinations` must stay inside `projectDir`. When `localConfigSource` is set, `onlyVaultConfigs` defaults to `true` so personal configs for unrelated mods in a Prism instance are not copied into `run/config/`.
- `updateVHJarVersion`
  - Updates `gradle.properties` with the resolved CurseForge jar file ID, preserving line endings and formatting.
  - Supports single-version (`vhJarVersionPropName` + `vhVersion`) or multi-profile (`vhVersionProperties`, e.g. both remastered and regular VH3 in one command).
- `getVersionInfo` — prints the resolved VH version, pack zip URL, and jar file ID.
- `printAvailableVersions` — lists all versions from the metadata provider with `(latest, latest-remastered, latest-regular)` tags.
- `reportModdedConfigs` — scans `config/the_vault/**/*.json` and reports any remaining non-allowed namespaced IDs.
- `deleteVaultConfigs` — safely deletes `<dest>/config/the_vault` (set `deleteAllConfigs = true` for legacy full `config/` + `defaultconfigs/` wipe).

## Configuration

Everything is optional with sensible defaults:

```groovy
vhaddon {
    vhVersion = "latest-remastered" // "latest-remastered", "latest-regular", or exact e.g. "3.22.3" / "remastered-4.0.3"
    configDestinations = ["run"]    // e.g. ["run", "run-server"]
    moddedConfigDestinations = []   // optional unsanitized destinations (e.g. for datagen)
    vhJarVersionPropName = "vault_hunters_version"
    // Optional: update both Remastered and Regular VH3 properties in one pass
    // vhVersionProperties = [
    //     vault_hunters_remastered_version: "latest-remastered",
    //     vault_hunters_regular_version: "latest-regular"
    // ]
    zipUrl = null                   // custom HTTPS modpack zip URL
    localConfigSource = null        // local .minecraft / Prism folder or .zip (or -Pvhaddon.localConfigSource=...)
    allowedItemNamespaces = ["minecraft", "the_vault"]
    cacheDownloads = true
    cleanDestinationVaultConfigs = true
    copyDefaultConfigs = true
    onlyVaultConfigs = false
    lenientSanitize = false
    allowInsecureHttp = false
    deleteAllConfigs = false
}
```
