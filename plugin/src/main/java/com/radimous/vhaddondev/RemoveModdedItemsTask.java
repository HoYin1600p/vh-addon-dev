package com.radimous.vhaddondev;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Path;
import java.util.Set;

@DisableCachingByDefault(because = "Modifies config files, not worth caching")
public class RemoveModdedItemsTask extends DefaultTask {
    public RemoveModdedItemsTask() {
        this.setDescription("Removes modded items from configs");
        this.dependsOn("moveModdedConfigs");
    }

    @TaskAction
    public void perform() {

        java.nio.file.Path packDir = getProject().getBuildDir().toPath().resolve("pack");
        String overridesDir = getProject().getExtensions().findByType(VhAddonDevExtension.class).getOverridesDir().get();
        Set<String> allowedNamespaces = Set.copyOf(getProject().getExtensions().findByType(VhAddonDevExtension.class).getAllowedItemNamespaces().get());
        try {
            java.nio.file.Path configDir = packDir.resolve(overridesDir).resolve("config");
            removeModdedItemsFromAltar(configDir, allowedNamespaces);
            removeModdedItemsFromEnchantments(configDir, allowedNamespaces);
            removeModdedItemsFromPaxel(configDir, allowedNamespaces);
        } catch (Exception e) {
            System.out.println("An error occurred while processing config files: " + e.getMessage());
        }
    }

    private static boolean isModdedItem(String itemId, Set<String> allowedNamespaces) {
        String[] parts = itemId.split(":");
        if (parts.length != 2) {
            return false; // vanilla doesn't have namespaces, so if it doesn't have one, it's not modded
        }
        String namespace = parts[0];
        return !allowedNamespaces.contains(namespace);
    }

    private static void removeModdedItemsFromEnchantments(java.nio.file.Path configPath, Set<String> allowedNamespaces) {
        Path enchantmentsConfigPath = configPath.resolve("the_vault").resolve("gear_enchantment.json");
        try {
            String content = java.nio.file.Files.readString(enchantmentsConfigPath);
            org.json.JSONObject json = new org.json.JSONObject(content);
            if (json.has("costs") && json.get("costs") instanceof org.json.JSONObject) {
                org.json.JSONObject costs = json.getJSONObject("costs");
                org.json.JSONObject filteredCosts = new org.json.JSONObject();
                for (String key : costs.keySet()) {
                    if (!isModdedItem(key, allowedNamespaces)) {
                        filteredCosts.put(key, costs.get(key));
                    }
                }
                json.put("costs", filteredCosts);
                java.nio.file.Files.writeString(enchantmentsConfigPath, json.toString(4));
                System.out.println("Removed modded items from " + enchantmentsConfigPath.getFileName());
            } else {
                System.out.println("No 'costs' object found or it's not a JSON object in " + enchantmentsConfigPath.getFileName());
            }
        } catch (Exception e) {
            System.out.println("An error occurred while removing modded items from " + enchantmentsConfigPath.getFileName() + ": " + e.getMessage());
        }
    }

    private static void removeModdedItemsFromPaxel(java.nio.file.Path configPath, Set<String> allowedNamespaces) {
        Path paxelConfigPath = configPath.resolve("the_vault/paxel.json");
        try {
            String content = java.nio.file.Files.readString(paxelConfigPath);
            org.json.JSONObject json = new org.json.JSONObject(content);
            if (json.has("PULVERIZING_MAP") && json.get("PULVERIZING_MAP") instanceof org.json.JSONObject) {
                org.json.JSONObject pulverizingMap = json.getJSONObject("PULVERIZING_MAP");
                org.json.JSONObject filteredMap = new org.json.JSONObject();
                for (String key : pulverizingMap.keySet()) {
                    Object entry = pulverizingMap.get(key);
                    if (!(entry instanceof org.json.JSONObject)) {
                        filteredMap.put(key, entry);
                        continue;
                    }

                    org.json.JSONObject value = (org.json.JSONObject) entry;
                    String outputItem = extractPaxelOutputItemId(value.opt("item"));
                    if (outputItem == null || !isModdedItem(outputItem, allowedNamespaces)) {
                        filteredMap.put(key, value);
                    }
                }
                json.put("PULVERIZING_MAP", filteredMap);
                java.nio.file.Files.writeString(paxelConfigPath, json.toString(4));
                System.out.println("Removed modded items from " + paxelConfigPath.getFileName());
            } else {
                System.out.println("No 'PULVERIZING_MAP' object found or it's not a JSON object in " + paxelConfigPath.getFileName());
            }
        } catch (Exception e) {
            System.out.println("An error occurred while removing modded items from " + paxelConfigPath.getFileName() + ": " + e.getMessage());
        }
    }

    static String extractPaxelOutputItemId(Object itemNode) {
        if (itemNode instanceof String) {
            return (String) itemNode;
        }

        if (itemNode instanceof org.json.JSONObject) {
            Object nestedItem = ((org.json.JSONObject) itemNode).opt("item");
            if (nestedItem instanceof String) {
                return (String) nestedItem;
            }
        }

        return null;
    }

    private static void removeModdedItemsFromAltar(java.nio.file.Path configPath, Set<String> allowedNamespaces) {

        java.nio.file.Path altarConfigPath = configPath.resolve("the_vault").resolve("vault_altar").resolve("vault_altar_ingredients.json");
        try {
            String content = java.nio.file.Files.readString(altarConfigPath);
            org.json.JSONObject json = new org.json.JSONObject(content);
            if (json.has("LEVELS") && json.get("LEVELS") instanceof org.json.JSONObject) {
                org.json.JSONObject levels = json.getJSONObject("LEVELS");
                for (String levelKey : levels.keySet()) {
                    org.json.JSONObject level = levels.getJSONObject(levelKey);
                    for (String categoryName : level.keySet()) {
                        if (level.get(categoryName) instanceof org.json.JSONArray) {
                            org.json.JSONArray categoryList = level.getJSONArray(categoryName);
                            org.json.JSONArray filteredList = new org.json.JSONArray();
                            for (int i = 0; i < categoryList.length(); i++) {
                                org.json.JSONObject entry = categoryList.getJSONObject(i);
                                if (entry.has("value") && entry.getJSONObject("value").has("items") && entry.getJSONObject("value").get("items") instanceof org.json.JSONArray) {
                                    org.json.JSONArray items = entry.getJSONObject("value").getJSONArray("items");
                                    org.json.JSONArray filteredItems = new org.json.JSONArray();
                                    for (int j = 0; j < items.length(); j++) {
                                        org.json.JSONObject itemEntry = items.getJSONObject(j);
                                        if (itemEntry.has("item") && itemEntry.get("item") instanceof String) {
                                            String itemName = itemEntry.getString("item");
                                            if (!isModdedItem(itemName, allowedNamespaces)) {
                                                filteredItems.put(itemEntry);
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
                json.put("LEVELS", levels);
                java.nio.file.Files.writeString(altarConfigPath, json.toString(4));
                System.out.println("Removed modded items from " + altarConfigPath.getFileName());
            } else {
                System.out.println("No 'LEVELS' object found or it's not a JSON object in " + altarConfigPath.getFileName());
            }
        } catch (Exception e) {
            System.out.println("An error occurred while removing modded items from " + altarConfigPath.getFileName() + ": " + e.getMessage());
        }
    }
}

