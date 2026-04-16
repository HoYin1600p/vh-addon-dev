package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

public class Spirit {
    public static void removeModded(Path spiritConfigPath, Set<String> allowedNamespaces) {
        if (!Files.exists(spiritConfigPath)) {
            return;
        }
        try {
            int removedCount = 0;
            String content = Files.readString(spiritConfigPath);
            JSONObject json = new JSONObject(content);
            if (json.has("levelCosts") && json.get("levelCosts") instanceof JSONArray levelCosts) {
                for (int i = 0; i < levelCosts.length(); i++) {
                    JSONObject level = levelCosts.getJSONObject(i);

                    if (level.has("itemCost") && level.get("itemCost") instanceof JSONArray itemCost) {
                        JSONArray filteredItemCost = new JSONArray();
                        for (int j = 0; j < itemCost.length(); j++) {
                            Object pairObj = itemCost.get(j);
                            if (pairObj instanceof JSONArray pair && !pair.isEmpty()) {
                                Object itemEntryObj = pair.get(0);
                                if (itemEntryObj instanceof JSONObject itemEntry && itemEntry.has("item") && itemEntry.get("item") instanceof String costItemName) {
                                    if (!RemoveUtil.isModdedItem(costItemName, allowedNamespaces)) {
                                        filteredItemCost.put(pair);
                                    } else {
                                        removedCount++;
                                    }
                                } else {
                                    filteredItemCost.put(pair); // If there's no item or it's not a string, keep the entry just in case
                                }
                            } else {
                                filteredItemCost.put(pairObj); // If it's not an array or doesn't have at least one element, keep it just in case
                            }
                        }
                        level.put("itemCost", filteredItemCost);
                    }
                }
                if (removedCount > 0) {
                    json.put("levelCosts", levelCosts);
                    Files.writeString(spiritConfigPath, json.toString(4));
                    VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded items from {}", removedCount, spiritConfigPath.getFileName());
                }
            } else {
                VhAddonDevPlugin.LOGGER.error("No 'levelCosts' array found or it's not a JSON array in {}", spiritConfigPath.getFileName());
            }
        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error("An error occurred while removing modded items from {}: {}", spiritConfigPath.getFileName(), e.getMessage());
        }
    }
}

/*
*  def inputFile = file("${outputDir}/Wolds-Vaults-master/config/the_vault/spirit.json")
        def json = new JsonSlurper().parseText(inputFile.text)


        if (json.levelCosts instanceof List) {
            json.levelCosts.each { level ->
                if (level.item instanceof String && !allowedNamespaces.any { ns -> level.item.startsWith(ns) }) {
                    level.item = null
                }

                if (level.itemCost instanceof List) {
                    level.itemCost = level.itemCost.collect { pair ->
                        if (pair instanceof List && pair.size() >= 1) {
                            def itemEntry = pair[0]
                            if (itemEntry?.item instanceof String) {
                                allowedNamespaces.any { ns -> itemEntry.item.startsWith(ns) } ? pair : null
                            } else {
                                pair
                            }
                        } else {
                            pair
                        }
                    }.findAll { it != null }
                }
            }
        } else {
            println "levelCosts array not found or malformed"
        }
*
*
*
*
* */