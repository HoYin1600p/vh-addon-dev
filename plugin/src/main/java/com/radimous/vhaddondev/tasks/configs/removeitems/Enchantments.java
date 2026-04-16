package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

public class Enchantments {
    public static void removeModded(Path enchantmentsConfigPath, Set<String> allowedNamespaces) {
        if (!Files.exists(enchantmentsConfigPath)) {
            return;
        }
        try {
            int removedCount = 0;
            String content = Files.readString(enchantmentsConfigPath);
            JSONObject json = new JSONObject(content);
            if (json.has("costs") && json.get("costs") instanceof JSONObject costs) {
                JSONObject filteredCosts = new JSONObject();
                for (String key : costs.keySet()) {
                    if (!RemoveUtil.isModdedItem(key, allowedNamespaces)) {
                        filteredCosts.put(key, costs.get(key));
                    } else {
                        removedCount++;
                    }
                }
                if (removedCount > 0) {
                    json.put("costs", filteredCosts);
                    Files.writeString(enchantmentsConfigPath, json.toString(4));
                    VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded items from {}", removedCount, enchantmentsConfigPath.getFileName());
                }
            } else {
                VhAddonDevPlugin.LOGGER.error("No 'costs' object found or it's not a JSON object in {}", enchantmentsConfigPath.getFileName());
            }
        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error("An error occurred while removing modded items from {}: {}", enchantmentsConfigPath.getFileName(), e.getMessage());
        }
    }
}
