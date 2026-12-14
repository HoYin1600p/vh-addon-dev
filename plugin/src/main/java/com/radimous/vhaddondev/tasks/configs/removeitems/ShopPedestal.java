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
 * Sanitizes {@code shop_pedestal.json} (regular VH3 and VH3 Remastered) as well as optional
 * addon variants ({@code omega_shop_pedestal.json}, {@code spooky_shop_pedestal.json}).
 */
public final class ShopPedestal {
    private ShopPedestal() {
    }

    /**
     * Removes trades whose {@code OFFER} or {@code CURRENCY} references a modded item,
     * and ensures no tier retains an empty {@code TRADE_POOL} (which fails {@code ShopPedestalConfig.isValid()}).
     *
     * @param shopPedestalConfigPath path to the shop pedestal JSON file
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path shopPedestalConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = shopPedestalConfigPath.getFileName().toString();
        if (!Files.exists(shopPedestalConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(shopPedestalConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!json.has("LEVELS") || !(json.get("LEVELS") instanceof JSONArray levels)) {
            throw new IllegalStateException("No 'LEVELS' array found in " + displayName);
        }

        int removedCount = 0;
        List<String> warnings = new ArrayList<>();
        JSONArray keptLevels = new JSONArray();

        for (int i = 0; i < levels.length(); i++) {
            Object rawLevel = levels.get(i);
            if (!(rawLevel instanceof JSONObject level)) {
                keptLevels.put(rawLevel);
                continue;
            }
            if (level.has("TRADE_POOL") && level.get("TRADE_POOL") instanceof JSONArray tradePool) {
                int originalPoolSize = tradePool.length();
                JSONArray filteredTradePool = new JSONArray();
                for (int j = 0; j < tradePool.length(); j++) {
                    Object rawEntry = tradePool.get(j);
                    if (!(rawEntry instanceof JSONObject entry)) {
                        filteredTradePool.put(rawEntry);
                        continue;
                    }
                    if (isModdedTradeEntry(entry, allowedNamespaces)) {
                        removedCount++;
                    } else {
                        filteredTradePool.put(entry);
                    }
                }
                if (originalPoolSize > 0 && filteredTradePool.isEmpty()) {
                    warnings.add(displayName + " tier MIN_LEVEL=" + level.optInt("MIN_LEVEL", -1)
                            + " had all trades removed; dropping empty tier to keep ShopPedestalConfig valid");
                    continue;
                }
                level.put("TRADE_POOL", filteredTradePool);
            }
            keptLevels.put(level);
        }

        if (levels.length() > 0 && keptLevels.isEmpty()) {
            warnings.add(displayName + " had all tiers emptied; inserting vanilla fallback trade so ShopPedestalConfig stays valid");
            keptLevels.put(createFallbackTier());
        }

        if (removedCount > 0) {
            json.put("LEVELS", keptLevels);
            Files.writeString(shopPedestalConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded trades from {}", removedCount, displayName);
        }
        return new SanitizeResult(displayName, true, removedCount, List.copyOf(warnings));
    }

    private static boolean isModdedTradeEntry(JSONObject entry, Set<String> allowedNamespaces) {
        if (!(entry.opt("value") instanceof JSONObject value)) {
            return false;
        }
        String offerItem = RemoveUtil.extractItemId(value.opt("OFFER"));
        if (offerItem != null && RemoveUtil.isModdedItem(offerItem, allowedNamespaces)) {
            return true;
        }
        Object currency = value.opt("CURRENCY");
        if (currency instanceof String currencyItem && RemoveUtil.isModdedItem(currencyItem, allowedNamespaces)) {
            return true;
        }
        return false;
    }

    private static JSONObject createFallbackTier() {
        JSONObject offer = new JSONObject().put("item", "minecraft:diorite");
        JSONObject value = new JSONObject()
                .put("OFFER", offer)
                .put("CURRENCY", "the_vault:vault_bronze")
                .put("MIN_COST", 1)
                .put("MAX_COST", 2);
        JSONObject trade = new JSONObject()
                .put("value", value)
                .put("weight", 1);
        return new JSONObject()
                .put("MIN_LEVEL", 0)
                .put("TRADE_POOL", new JSONArray().put(trade));
    }
}
