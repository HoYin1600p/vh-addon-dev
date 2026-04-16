package com.radimous.vhaddondev.tasks.configs.removeitems;

import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

public class Paxel {
    public static void removeModded(Path paxelConfigPath, Set<String> allowedNamespaces) {
        if (!Files.exists(paxelConfigPath)) {
            return;
        }
        try {
            int removedCount = 0;
            String content = Files.readString(paxelConfigPath);
            JSONObject json = new JSONObject(content);
            if (json.has("PULVERIZING_MAP") && json.get("PULVERIZING_MAP") instanceof JSONObject pulverizingMap) {
                JSONObject filteredMap = new JSONObject();
                for (String key : pulverizingMap.keySet()) {
                    Object entry = pulverizingMap.get(key);
                    if (!(entry instanceof JSONObject)) {
                        filteredMap.put(key, entry);
                        continue;
                    }

                    JSONObject value = (JSONObject) entry;
                    String outputItem = extractPaxelOutputItemId(value.opt("item"));
                    if (outputItem == null || !RemoveUtil.isModdedItem(outputItem, allowedNamespaces)) {
                        filteredMap.put(key, value);
                    } else {
                        removedCount++;
                    }
                }
                if (removedCount > 0) {
                    json.put("PULVERIZING_MAP", filteredMap);
                    Files.writeString(paxelConfigPath, json.toString(4));
                    System.out.println("Removed " + removedCount + " modded items from " + paxelConfigPath.getFileName());
                }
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

        if (itemNode instanceof JSONObject) {
            Object nestedItem = ((JSONObject) itemNode).opt("item");
            if (nestedItem instanceof String) {
                return (String) nestedItem;
            }
        }

        return null;
    }
}
