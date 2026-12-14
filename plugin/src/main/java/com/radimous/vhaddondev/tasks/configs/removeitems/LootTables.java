package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Sanitizes Vault Hunters core loot table JSON files (under {@code gen/<ver>/loot_tables/*.json})
 * by recursively removing modded {@code ItemLootEntry} references so {@code ItemLootEntry.readJson}
 * does not spam ERROR logs or substitute {@code the_vault:error_item}.
 */
public final class LootTables {
    private LootTables() {
    }

    /**
     * Result of filtering a loot table {@code entries} or {@code pool} array.
     *
     * @param filtered sanitized JSON array
     * @param removedCount number of modded items or emptied sub-pools removed
     */
    record FilterStats(JSONArray filtered, int removedCount) {
    }

    /**
     * Removes modded item entries from a Vault Hunters loot table JSON file.
     *
     * @param lootTablePath path to a loot table JSON file
     * @param displayName friendly relative path for logging
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path lootTablePath, String displayName, Set<String> allowedNamespaces) throws IOException {
        if (!Files.exists(lootTablePath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(lootTablePath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!(json.opt("entries") instanceof JSONArray entries)) {
            return SanitizeResult.of(displayName, 0);
        }

        FilterStats stats = filterEntriesArray(entries, allowedNamespaces);
        if (stats.removedCount() > 0) {
            json.put("entries", stats.filtered());
            Files.writeString(lootTablePath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded loot entries from {}", stats.removedCount(), displayName);
        }
        return SanitizeResult.of(displayName, stats.removedCount());
    }

    static FilterStats filterEntriesArray(JSONArray entries, Set<String> allowedNamespaces) {
        JSONArray kept = new JSONArray();
        int removed = 0;
        for (int i = 0; i < entries.length(); i++) {
            Object raw = entries.get(i);
            if (!(raw instanceof JSONObject entry)) {
                kept.put(raw);
                continue;
            }
            if (entry.opt("pool") instanceof JSONArray pool) {
                FilterStats poolStats = filterPoolArray(pool, allowedNamespaces);
                removed += poolStats.removedCount();
                if (!poolStats.filtered().isEmpty()) {
                    entry.put("pool", poolStats.filtered());
                    kept.put(entry);
                } else if (!pool.isEmpty()) {
                    removed++;
                } else {
                    kept.put(entry);
                }
            } else {
                kept.put(entry);
            }
        }
        return new FilterStats(kept, removed);
    }

    static FilterStats filterPoolArray(JSONArray pool, Set<String> allowedNamespaces) {
        JSONArray kept = new JSONArray();
        int removed = 0;
        for (int i = 0; i < pool.length(); i++) {
            Object raw = pool.get(i);
            if (!(raw instanceof JSONObject entry)) {
                kept.put(raw);
                continue;
            }
            if (entry.has("item")) {
                String itemId = RemoveUtil.extractItemId(entry.opt("item"));
                if (itemId != null && RemoveUtil.isModdedItem(itemId, allowedNamespaces)) {
                    removed++;
                } else {
                    kept.put(entry);
                }
            } else if (entry.opt("pool") instanceof JSONArray nestedPool) {
                FilterStats nestedStats = filterPoolArray(nestedPool, allowedNamespaces);
                removed += nestedStats.removedCount();
                if (!nestedStats.filtered().isEmpty()) {
                    entry.put("pool", nestedStats.filtered());
                    kept.put(entry);
                } else if (!nestedPool.isEmpty()) {
                    removed++;
                } else {
                    kept.put(entry);
                }
            } else {
                kept.put(entry);
            }
        }
        return new FilterStats(kept, removed);
    }
}
