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
 * Sanitizes {@code tool/pulverizing.json} by removing modded input block keys and modded
 * {@code ItemLootEntry} outputs so {@code ToolPulverizingConfig} does not log errors or drop {@code error_item}.
 */
public final class Pulverizing {
    private Pulverizing() {
    }

    /**
     * Removes modded input keys and modded loot outputs from {@code tool/pulverizing.json}.
     *
     * @param pulverizingConfigPath path to {@code tool/pulverizing.json}
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path pulverizingConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = "tool/pulverizing.json";
        if (!Files.exists(pulverizingConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(pulverizingConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!(json.opt("loot") instanceof JSONObject loot)) {
            return SanitizeResult.of(displayName, 0);
        }

        int removedCount = 0;
        JSONObject filteredLoot = new JSONObject();

        for (String blockKey : loot.keySet()) {
            if (RemoveUtil.isModdedItem(blockKey, allowedNamespaces)) {
                removedCount++;
                continue;
            }
            Object rawEntries = loot.get(blockKey);
            if (!(rawEntries instanceof JSONArray entries)) {
                filteredLoot.put(blockKey, rawEntries);
                continue;
            }
            LootTables.FilterStats stats = LootTables.filterEntriesArray(entries, allowedNamespaces);
            removedCount += stats.removedCount();
            if (!stats.filtered().isEmpty()) {
                filteredLoot.put(blockKey, stats.filtered());
            } else if (!entries.isEmpty()) {
                // Entire pulverize rule only produced modded items; drop key so it does not roll nothing
                removedCount++;
            }
        }

        if (removedCount > 0) {
            json.put("loot", filteredLoot);
            Files.writeString(pulverizingConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded entries from {}", removedCount, displayName);
        }
        return SanitizeResult.of(displayName, removedCount);
    }
}
