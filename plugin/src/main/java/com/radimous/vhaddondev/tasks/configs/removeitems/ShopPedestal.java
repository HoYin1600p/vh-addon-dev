package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

public class ShopPedestal {
    public static void removeModded(Path shopPedestalConfigPath, Set<String> allowedNamespaces) {
        if (!Files.exists(shopPedestalConfigPath)) {
            return;
        }
        try {
            String content = Files.readString(shopPedestalConfigPath);
            JSONObject json = new JSONObject(content);
            int removedCount = 0;
            if (json.has("LEVELS") && json.get("LEVELS") instanceof JSONArray levels) {
                for (int i = 0; i < levels.length(); i++) {
                    JSONObject level = levels.getJSONObject(i);
                    if (level.has("TRADE_POOL") && level.get("TRADE_POOL") instanceof JSONArray tradePool) {
                        JSONArray filteredTradePool = new JSONArray();
                        for (int j = 0; j < tradePool.length(); j++) {
                            JSONObject entry = tradePool.getJSONObject(j);
                            if (entry.has("value") && entry.getJSONObject("value").has("OFFER") && entry.getJSONObject("value").get("OFFER") instanceof JSONObject offer) {
                                if (offer.has("item") && offer.get("item") instanceof String itemName) {
                                    if (!RemoveUtil.isModdedItem(itemName, allowedNamespaces)) {
                                        filteredTradePool.put(entry);
                                    } else {
                                        removedCount++;
                                    }
                                } else {
                                    filteredTradePool.put(entry); // If there's no item or it's not a string, keep the entry just in case
                                }
                            } else {
                                filteredTradePool.put(entry); // If there's no OFFER or it's not a JSON object, keep the entry just in case
                            }
                        }
                        level.put("TRADE_POOL", filteredTradePool);
                    }
                }
                if (removedCount > 0) {
                    json.put("LEVELS", levels);
                    Files.writeString(shopPedestalConfigPath, json.toString(4));
                    VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded items from {}", removedCount, shopPedestalConfigPath.getFileName());
                }
            } else {
                VhAddonDevPlugin.LOGGER.error("No 'LEVELS' array found or it's not a JSON array in {}", shopPedestalConfigPath.getFileName());
            }
        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error("An error occurred while removing modded items from {}: {}", shopPedestalConfigPath.getFileName(), e.getMessage());
        }
    }
}