package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Sanitizes {@code paxel.json} by removing modded output items from {@code PULVERIZING_MAP}
 * and modded item keys from {@code TIER_VALUES}.
 */
public final class Paxel {
    private Paxel() {
    }

    /**
     * Removes modded entries from {@code paxel.json}.
     *
     * @param paxelConfigPath path to {@code paxel.json}
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path paxelConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = paxelConfigPath.getFileName().toString();
        if (!Files.exists(paxelConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(paxelConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!json.has("PULVERIZING_MAP") || !(json.get("PULVERIZING_MAP") instanceof JSONObject pulverizingMap)) {
            throw new IllegalStateException("No 'PULVERIZING_MAP' JSON object found in " + displayName);
        }

        int removedCount = 0;
        JSONObject filteredMap = new JSONObject();
        for (String key : pulverizingMap.keySet()) {
            Object entry = pulverizingMap.get(key);
            if (!(entry instanceof JSONObject value)) {
                filteredMap.put(key, entry);
                continue;
            }
            String outputItem = extractPaxelOutputItemId(value.opt("item"));
            if (outputItem == null || !RemoveUtil.isModdedItem(outputItem, allowedNamespaces)) {
                filteredMap.put(key, value);
            } else {
                removedCount++;
            }
        }
        json.put("PULVERIZING_MAP", filteredMap);

        if (json.has("TIER_VALUES") && json.get("TIER_VALUES") instanceof JSONObject tierValues) {
            JSONObject filteredTiers = new JSONObject();
            for (String key : tierValues.keySet()) {
                if (RemoveUtil.isModdedItem(key, allowedNamespaces)) {
                    removedCount++;
                } else {
                    filteredTiers.put(key, tierValues.get(key));
                }
            }
            json.put("TIER_VALUES", filteredTiers);
        }

        if (removedCount > 0) {
            Files.writeString(paxelConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded entries from {}", removedCount, displayName);
        }
        return SanitizeResult.of(displayName, removedCount);
    }

    static String extractPaxelOutputItemId(Object itemNode) {
        return RemoveUtil.extractItemId(itemNode);
    }
}
