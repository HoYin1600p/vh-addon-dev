package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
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
                if (removedCount > 0) {
                    json.put("PULVERIZING_MAP", filteredMap);
                    Files.writeString(paxelConfigPath, json.toString(4));
                    VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded items from {}", removedCount, paxelConfigPath.getFileName());
                }
            } else {
                VhAddonDevPlugin.LOGGER.error("No 'PULVERIZING_MAP' object found or it's not a JSON object in {}", paxelConfigPath.getFileName());
            }
        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error("An error occurred while removing modded items from {}: {}", paxelConfigPath.getFileName(), e.getMessage());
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
