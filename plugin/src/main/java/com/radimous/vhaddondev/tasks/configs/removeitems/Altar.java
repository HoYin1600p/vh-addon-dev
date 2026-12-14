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
 * Sanitizes {@code vault_altar/vault_altar_ingredients.json} for both regular VH3 ({@code LEVELS} only)
 * and VH3 Remastered ({@code LEVELS} + {@code EXOTIC_LEVELS}, {@code tags}, and {@code exclude}).
 */
public final class Altar {
    private Altar() {
    }

    /**
     * Removes modded items, excludes, and non-allowed tags from the Vault Altar ingredients config.
     *
     * @param altarConfigPath path to {@code vault_altar_ingredients.json}
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path altarConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = altarConfigPath.getFileName().toString();
        if (!Files.exists(altarConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(altarConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        List<String> warnings = new ArrayList<>();

        int removedCount = 0;
        if (!json.has("LEVELS") || !(json.get("LEVELS") instanceof JSONObject)) {
            throw new IllegalStateException("No 'LEVELS' JSON object found in " + displayName);
        }
        removedCount += removeModdedFromLevels(json, "LEVELS", allowedNamespaces, warnings);

        // EXOTIC_LEVELS exists in VH3 Remastered (4.0+ / 22.0.3+) and is absent in regular VH3
        if (json.has("EXOTIC_LEVELS")) {
            if (json.get("EXOTIC_LEVELS") instanceof JSONObject) {
                removedCount += removeModdedFromLevels(json, "EXOTIC_LEVELS", allowedNamespaces, warnings);
            } else {
                warnings.add("'EXOTIC_LEVELS' in " + displayName + " is not a JSON object; skipping");
            }
        }

        if (removedCount > 0) {
            Files.writeString(altarConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded entries from {}", removedCount, displayName);
        }
        return new SanitizeResult(displayName, true, removedCount, List.copyOf(warnings));
    }

    private static int removeModdedFromLevels(
            JSONObject json,
            String levelsName,
            Set<String> allowedNamespaces,
            List<String> warnings
    ) {
        JSONObject levels = json.getJSONObject(levelsName);
        int removedCount = 0;

        for (String levelKey : levels.keySet()) {
            if (!(levels.get(levelKey) instanceof JSONObject level)) {
                continue;
            }

            for (String categoryName : level.keySet()) {
                if (!(level.get(categoryName) instanceof JSONArray categoryList)) {
                    continue;
                }
                int originalCategorySize = categoryList.length();
                JSONArray filteredList = new JSONArray();

                for (int i = 0; i < categoryList.length(); i++) {
                    Object rawEntry = categoryList.get(i);
                    if (!(rawEntry instanceof JSONObject entry)) {
                        filteredList.put(rawEntry);
                        continue;
                    }

                    boolean hasItemsField = false;
                    boolean hasTagsField = false;
                    int keptItems = 0;
                    int keptTags = 0;

                    if (entry.has("value") && entry.get("value") instanceof JSONObject value) {
                        if (value.has("items") && value.get("items") instanceof JSONArray items) {
                            hasItemsField = true;
                            JSONArray filteredItems = new JSONArray();
                            for (int j = 0; j < items.length(); j++) {
                                Object rawItem = items.get(j);
                                String itemName = RemoveUtil.extractItemId(rawItem);
                                if (itemName != null && RemoveUtil.isModdedItem(itemName, allowedNamespaces)) {
                                    removedCount++;
                                } else {
                                    filteredItems.put(rawItem);
                                }
                            }
                            keptItems = filteredItems.length();
                            value.put("items", filteredItems);
                        }

                        if (value.has("tags") && value.get("tags") instanceof JSONArray tags) {
                            hasTagsField = true;
                            JSONArray filteredTags = new JSONArray();
                            for (int j = 0; j < tags.length(); j++) {
                                Object rawTag = tags.get(j);
                                if (rawTag instanceof String tagName) {
                                    if (!RemoveUtil.isModdedTag(tagName, allowedNamespaces)) {
                                        filteredTags.put(tagName);
                                    } else {
                                        removedCount++;
                                    }
                                } else {
                                    filteredTags.put(rawTag);
                                }
                            }
                            keptTags = filteredTags.length();
                            value.put("tags", filteredTags);
                        }

                        if (value.has("exclude") && value.get("exclude") instanceof JSONArray excludes) {
                            JSONArray filteredExcludes = new JSONArray();
                            for (int j = 0; j < excludes.length(); j++) {
                                Object rawExclude = excludes.get(j);
                                if (rawExclude instanceof String excludeName) {
                                    if (!RemoveUtil.isModdedItem(excludeName, allowedNamespaces)) {
                                        filteredExcludes.put(excludeName);
                                    } else {
                                        removedCount++;
                                    }
                                } else {
                                    filteredExcludes.put(rawExclude);
                                }
                            }
                            value.put("exclude", filteredExcludes);
                        }
                    }

                    // Keep entry only if it still has items or tags (or declared neither field)
                    boolean keep = (hasItemsField && keptItems > 0)
                            || (hasTagsField && keptTags > 0)
                            || (!hasItemsField && !hasTagsField);
                    if (keep) {
                        filteredList.put(entry);
                    } else {
                        removedCount++;
                    }
                }

                if (originalCategorySize > 0 && filteredList.isEmpty()) {
                    warnings.add("Altar " + levelsName + "." + levelKey + "." + categoryName + " became empty after filtering");
                }
                level.put(categoryName, filteredList);
            }
        }

        return removedCount;
    }
}
