package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

public class Altar {

    public static void removeModded(Path altarConfigPath, Set<String> allowedNamespaces) {
        if (!Files.exists(altarConfigPath)) {
            return;
        }

        try {
            int removedCount = 0;
            String content = Files.readString(altarConfigPath);
            JSONObject json = new JSONObject(content);

            removedCount += removeModdedFromLevels(json, "LEVELS", allowedNamespaces);
            removedCount += removeModdedFromLevels(json, "EXOTIC_LEVELS", allowedNamespaces);

            if (removedCount > 0) {
                Files.writeString(altarConfigPath, json.toString(4));
                VhAddonDevPlugin.LOGGER.lifecycle(
                        "Removed {} modded items from {}",
                        removedCount,
                        altarConfigPath.getFileName()
                );
            }

        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error(
                    "An error occurred while removing modded items from {}: {}",
                    altarConfigPath.getFileName(),
                    e.getMessage()
            );
        }
    }

    private static int removeModdedFromLevels(
            JSONObject json,
            String levelsName,
            Set<String> allowedNamespaces
    ) {
        if (!json.has(levelsName) || !(json.get(levelsName) instanceof JSONObject levels)) {
            VhAddonDevPlugin.LOGGER.error(
                    "No '{}' object found or it's not a JSON object in {}",
                    levelsName,
                    json
            );
            return 0;
        }

        int removedCount = 0;

        for (String levelKey : levels.keySet()) {
            JSONObject level = levels.getJSONObject(levelKey);

            for (String categoryName : level.keySet()) {
                if (level.get(categoryName) instanceof JSONArray categoryList) {
                    JSONArray filteredList = new JSONArray();

                    for (int i = 0; i < categoryList.length(); i++) {
                        JSONObject entry = categoryList.getJSONObject(i);

                        if (entry.has("value")
                                && entry.getJSONObject("value").has("items")
                                && entry.getJSONObject("value").get("items") instanceof JSONArray items) {

                            JSONArray filteredItems = new JSONArray();

                            for (int j = 0; j < items.length(); j++) {
                                JSONObject itemEntry = items.getJSONObject(j);

                                if (itemEntry.has("item")
                                        && itemEntry.get("item") instanceof String itemName) {

                                    if (!RemoveUtil.isModdedItem(itemName, allowedNamespaces)) {
                                        filteredItems.put(itemEntry);
                                    } else {
                                        removedCount++;
                                    }
                                }
                            }

                            entry.getJSONObject("value").put("items", filteredItems);
                            filteredList.put(entry);
                        }
                    }

                    level.put(categoryName, filteredList);
                }
            }
        }

        json.put(levelsName, levels);
        return removedCount;
    }
}