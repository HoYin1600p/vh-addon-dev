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
 * Sanitizes {@code antiques.json} by removing modded {@code ItemStack} entries from
 * {@code AntiqueRewardItemList} reward tables.
 */
public final class Antiques {
    private Antiques() {
    }

    /**
     * Removes modded reward items from {@code antiques.<id>.reward.results[]}.
     *
     * @param antiquesConfigPath path to {@code antiques.json}
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path antiquesConfigPath, Set<String> allowedNamespaces) throws IOException {
        String displayName = antiquesConfigPath.getFileName().toString();
        if (!Files.exists(antiquesConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(antiquesConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        if (!(json.opt("antiques") instanceof JSONObject antiques)) {
            return SanitizeResult.of(displayName, 0);
        }

        int removedCount = 0;
        List<String> warnings = new ArrayList<>();

        for (String antiqueId : antiques.keySet()) {
            if (!(antiques.get(antiqueId) instanceof JSONObject entry)) {
                continue;
            }
            if (!(entry.opt("reward") instanceof JSONObject reward)) {
                continue;
            }
            if (!(reward.opt("results") instanceof JSONArray results)) {
                continue;
            }
            int originalSize = results.length();
            JSONArray filtered = new JSONArray();
            for (int i = 0; i < results.length(); i++) {
                Object rawResult = results.get(i);
                String itemId = RemoveUtil.extractItemId(rawResult);
                if (itemId != null && RemoveUtil.isModdedItem(itemId, allowedNamespaces)) {
                    removedCount++;
                } else {
                    filtered.put(rawResult);
                }
            }
            if (originalSize > 0 && filtered.isEmpty()) {
                warnings.add("Antique '" + antiqueId + "' reward results became empty after filtering");
            }
            reward.put("results", filtered);
        }

        if (removedCount > 0) {
            Files.writeString(antiquesConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded reward items from {}", removedCount, displayName);
        }
        return new SanitizeResult(displayName, true, removedCount, List.copyOf(warnings));
    }
}
