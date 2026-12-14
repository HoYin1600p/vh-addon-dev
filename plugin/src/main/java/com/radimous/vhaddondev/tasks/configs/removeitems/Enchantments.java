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
 * Sanitizes {@code gear_enchantment.json} by removing modded enchantment keys from {@code costs}
 * and modded item entries from each enchantment's {@code items} cost list.
 */
public final class Enchantments {
    private Enchantments() {
    }

    /**
     * Removes modded enchantment keys and modded cost items from {@code gear_enchantment.json}.
     *
     * @param enchantmentsConfigPath path to {@code gear_enchantment.json}
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path enchantmentsConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = enchantmentsConfigPath.getFileName().toString();
        if (!Files.exists(enchantmentsConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(enchantmentsConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!json.has("costs") || !(json.get("costs") instanceof JSONObject costs)) {
            throw new IllegalStateException("No 'costs' JSON object found in " + displayName);
        }

        int removedCount = 0;
        JSONObject filteredCosts = new JSONObject();

        for (String key : costs.keySet()) {
            if (RemoveUtil.isModdedItem(key, allowedNamespaces)) {
                removedCount++;
                continue;
            }
            Object rawCost = costs.get(key);
            if (rawCost instanceof JSONObject costObj && costObj.opt("items") instanceof JSONArray costItems) {
                JSONArray filteredItems = new JSONArray();
                for (int i = 0; i < costItems.length(); i++) {
                    Object rawItem = costItems.get(i);
                    String itemId = RemoveUtil.extractItemId(rawItem);
                    if (itemId != null && RemoveUtil.isModdedItem(itemId, allowedNamespaces)) {
                        removedCount++;
                    } else {
                        filteredItems.put(rawItem);
                    }
                }
                costObj.put("items", filteredItems);
            }
            filteredCosts.put(key, rawCost);
        }

        if (removedCount > 0) {
            json.put("costs", filteredCosts);
            Files.writeString(enchantmentsConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded entries from {}", removedCount, displayName);
        }
        return SanitizeResult.of(displayName, removedCount);
    }
}
