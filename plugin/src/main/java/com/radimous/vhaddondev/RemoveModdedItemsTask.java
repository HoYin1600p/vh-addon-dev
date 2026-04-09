package com.radimous.vhaddondev;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;

import java.util.Set;


public class RemoveModdedItemsTask extends DefaultTask {
    public RemoveModdedItemsTask() {
        this.setDescription("Removes modded items from configs");
        this.dependsOn("unzipPack");
    }

    private static final Set<String> ALLOWED_NAMESPACES = Set.of("minecraft", "the_vault");
    @TaskAction
    public void perform() {

        java.nio.file.Path packDir = getProject().getBuildDir().toPath().resolve("pack");
        try {
            java.nio.file.Path configDir = packDir.resolve("overrides/config");
            if (java.nio.file.Files.exists(configDir)) {
                java.nio.file.Files.walk(configDir).forEach(path -> {
                    if (java.nio.file.Files.isRegularFile(path) && path.toString().endsWith(".json")) {
                        String fileName = path.getFileName().toString();
                        if (fileName.equals("vault_altar_ingredients.json")) {
                            removeModdedItemsFromAltar(path);
                        } else if (fileName.equals("gear_enchantment.json")) {
                            removeModdedItemsFromEnchantments(path);
                        } else if (fileName.equals("paxel.json")) {
                            removeModdedItemsFromPaxel(path);
                        }
                    }
                });
            } else {
                System.out.println("Config directory not found: " + configDir);
            }
        } catch (Exception e) {
            System.out.println("An error occurred while processing config files: " + e.getMessage());
        }
    }

    private static boolean isModdedItem(String itemId) {
        String[] parts = itemId.split(":");
        if (parts.length != 2) {
            return false; // vanilla doesn't have namespaces, so if it doesn't have one, it's not modded
        }
        String namespace = parts[0];
        return !ALLOWED_NAMESPACES.contains(namespace);
    }

    private static void removeModdedItemsFromEnchantments(java.nio.file.Path configPath) {
        try {
            String content = java.nio.file.Files.readString(configPath);
            org.json.JSONObject json = new org.json.JSONObject(content);
            if (json.has("costs") && json.get("costs") instanceof org.json.JSONObject) {
                org.json.JSONObject costs = json.getJSONObject("costs");
                org.json.JSONObject filteredCosts = new org.json.JSONObject();
                for (String key : costs.keySet()) {
                    if (!isModdedItem(key)) {
                        filteredCosts.put(key, costs.get(key));
                    }
                }
                json.put("costs", filteredCosts);
                java.nio.file.Files.writeString(configPath, json.toString(4));
                System.out.println("Removed modded items from " + configPath.getFileName());
            } else {
                System.out.println("No 'costs' object found or it's not a JSON object in " + configPath.getFileName());
            }
        } catch (Exception e) {
            System.out.println("An error occurred while removing modded items from " + configPath.getFileName() + ": " + e.getMessage());
        }
    }

    private static void removeModdedItemsFromPaxel(java.nio.file.Path configPath) {
        try {
            String content = java.nio.file.Files.readString(configPath);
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
                    if (outputItem == null || !isModdedItem(outputItem)) {
                        filteredMap.put(key, value);
                    }
                }
                json.put("PULVERIZING_MAP", filteredMap);
                java.nio.file.Files.writeString(configPath, json.toString(4));
                System.out.println("Removed modded items from " + configPath.getFileName());
            } else {
                System.out.println("No 'PULVERIZING_MAP' object found or it's not a JSON object in " + configPath.getFileName());
            }
        } catch (Exception e) {
            System.out.println("An error occurred while removing modded items from " + configPath.getFileName() + ": " + e.getMessage());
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

    private static void removeModdedItemsFromAltar(java.nio.file.Path configPath) {
        try {
            String content = java.nio.file.Files.readString(configPath);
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
                                            if (!isModdedItem(itemName)) {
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
                java.nio.file.Files.writeString(configPath, json.toString(4));
                System.out.println("Removed modded items from " + configPath.getFileName());
            } else {
                System.out.println("No 'LEVELS' object found or it's not a JSON object in " + configPath.getFileName());
            }
        } catch (Exception e) {
            System.out.println("An error occurred while removing modded items from " + configPath.getFileName() + ": " + e.getMessage());
        }
    }
}

