package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Sanitizes {@code spirit.json} by removing modded items from {@code levelCosts[].itemCost}
 * and guarding {@code levelCosts[].item} against unregistered modded currency items.
 */
public final class Spirit {
    private static final String FALLBACK_CURRENCY = "the_vault:vault_gold";

    private Spirit() {
    }

    /**
     * Removes modded item costs and replaces modded currency items in {@code spirit.json}.
     *
     * @param spiritConfigPath path to {@code spirit.json}
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path spiritConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = spiritConfigPath.getFileName().toString();
        if (!Files.exists(spiritConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(spiritConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!json.has("levelCosts") || !(json.get("levelCosts") instanceof JSONArray levelCosts)) {
            throw new IllegalStateException("No 'levelCosts' JSON array found in " + displayName);
        }

        int removedCount = 0;
        List<String> warnings = new ArrayList<>();

        for (int i = 0; i < levelCosts.length(); i++) {
            if (!(levelCosts.get(i) instanceof JSONObject level)) {
                continue;
            }

            if (level.opt("item") instanceof String currencyItem
                    && RemoveUtil.isModdedItem(currencyItem, allowedNamespaces)) {
                level.put("item", FALLBACK_CURRENCY);
                removedCount++;
                warnings.add("Replaced modded currency '" + currencyItem + "' in " + displayName
                        + " levelCosts[" + i + "] with " + FALLBACK_CURRENCY);
            }

            if (level.has("itemCost") && level.get("itemCost") instanceof JSONArray itemCost) {
                JSONArray filteredItemCost = new JSONArray();
                for (int j = 0; j < itemCost.length(); j++) {
                    Object pairObj = itemCost.get(j);
                    if (pairObj instanceof JSONArray pair && !pair.isEmpty()) {
                        String costItemName = RemoveUtil.extractItemId(pair.get(0));
                        if (costItemName != null && RemoveUtil.isModdedItem(costItemName, allowedNamespaces)) {
                            removedCount++;
                        } else {
                            filteredItemCost.put(pair);
                        }
                    } else {
                        filteredItemCost.put(pairObj);
                    }
                }
                level.put("itemCost", filteredItemCost);
            }
        }

        if (removedCount > 0) {
            json.put("levelCosts", levelCosts);
            Files.writeString(spiritConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded entries from {}", removedCount, displayName);
        }
        return new SanitizeResult(displayName, true, removedCount, List.copyOf(warnings));
    }
}
