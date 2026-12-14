package com.radimous.vhaddondev.tasks.configs.removeitems;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Sanitizes Vault Hunters quest configs ({@code quest/quests.json}, {@code quest/sky_quests.json},
 * and localized {@code lang/<locale>/quest/*.json} variants) for both regular VH3 and VH3 Remastered.
 */
public final class Quests {
    private Quests() {
    }

    /**
     * Removes modded {@code ItemStack} reward items from {@code quests} and {@code legacyQuests}.
     *
     * @param questConfigPath path to a quest config JSON file
     * @param displayName friendly relative path for logging
     * @param allowedNamespaces namespaces to retain
     * @return sanitization outcome
     * @throws IOException on read/write failure
     */
    public static SanitizeResult removeModded(Path questConfigPath, String displayName, Set<String> allowedNamespaces) throws IOException {
        if (!Files.exists(questConfigPath)) {
            return SanitizeResult.missing(displayName);
        }

        String content = Files.readString(questConfigPath, StandardCharsets.UTF_8);
        JSONObject json = new JSONObject(content);
        int removedCount = 0;

        removedCount += filterQuestArray(json.optJSONArray("quests"), allowedNamespaces);
        removedCount += filterQuestArray(json.optJSONArray("legacyQuests"), allowedNamespaces);

        if (removedCount > 0) {
            Files.writeString(questConfigPath, json.toString(4), StandardCharsets.UTF_8);
            VhAddonDevPlugin.LOGGER.lifecycle("Removed {} modded reward items from {}", removedCount, displayName);
        }
        return SanitizeResult.of(displayName, removedCount);
    }

    private static int filterQuestArray(JSONArray quests, Set<String> allowedNamespaces) {
        if (quests == null) {
            return 0;
        }
        int removedCount = 0;
        for (int i = 0; i < quests.length(); i++) {
            if (!(quests.get(i) instanceof JSONObject quest)) {
                continue;
            }
            if (!(quest.opt("reward") instanceof JSONObject reward)) {
                continue;
            }
            if (!(reward.opt("items") instanceof JSONArray items)) {
                continue;
            }
            JSONArray filtered = new JSONArray();
            for (int j = 0; j < items.length(); j++) {
                Object rawItem = items.get(j);
                String itemId = RemoveUtil.extractItemId(rawItem);
                if (itemId != null && RemoveUtil.isModdedItem(itemId, allowedNamespaces)) {
                    removedCount++;
                } else {
                    filtered.put(rawItem);
                }
            }
            reward.put("items", filtered);
        }
        return removedCount;
    }
}
