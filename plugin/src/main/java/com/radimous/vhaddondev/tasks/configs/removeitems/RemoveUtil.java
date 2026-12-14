package com.radimous.vhaddondev.tasks.configs.removeitems;

import org.json.JSONObject;

import java.util.Set;

/**
 * Utility helpers for classifying namespaced Minecraft/Vault Hunters registry IDs and tags.
 */
public final class RemoveUtil {
    private RemoveUtil() {
    }

    /**
     * Returns {@code true} if {@code itemId} belongs to a namespace outside {@code allowedNamespaces}.
     * Leading {@code #} tag prefixes are stripped before extracting the namespace.
     * Unnamespaced vanilla shorthands (for example {@code "emerald"} or {@code "protection"}) are treated as allowed.
     * Malformed IDs with leading colons or multiple colons are treated as modded/invalid.
     *
     * @param itemId raw item, block, enchantment, or {@code #}-prefixed tag ID
     * @param allowedNamespaces namespaces permitted in the target dev environment
     * @return {@code true} if the ID should be removed/sanitized
     */
    public static boolean isModdedItem(String itemId, Set<String> allowedNamespaces) {
        if (itemId == null || itemId.isBlank()) {
            return false;
        }
        String normalized = itemId.trim();
        if (normalized.startsWith("#")) {
            normalized = normalized.substring(1);
        }
        int firstColon = normalized.indexOf(':');
        if (firstColon < 0) {
            return false; // Unnamespaced vanilla ID (e.g. "emerald", "protection")
        }
        if (firstColon == 0 || normalized.indexOf(':', firstColon + 1) >= 0) {
            return true; // Malformed resource location
        }
        String namespace = normalized.substring(0, firstColon);
        return !allowedNamespaces.contains(namespace);
    }

    /**
     * Returns {@code true} if {@code tagId} belongs to a namespace outside {@code allowedNamespaces}
     * and is not a built-in {@code forge} tag.
     *
     * @param tagId raw tag ID (with or without leading {@code #})
     * @param allowedNamespaces namespaces permitted in the target dev environment
     * @return {@code true} if the tag should be removed
     */
    public static boolean isModdedTag(String tagId, Set<String> allowedNamespaces) {
        if (tagId == null || tagId.isBlank()) {
            return false;
        }
        String normalized = tagId.trim();
        if (normalized.startsWith("#")) {
            normalized = normalized.substring(1);
        }
        int firstColon = normalized.indexOf(':');
        if (firstColon < 0) {
            return false;
        }
        if (firstColon == 0 || normalized.indexOf(':', firstColon + 1) >= 0) {
            return true;
        }
        String namespace = normalized.substring(0, firstColon);
        return !"forge".equals(namespace) && !allowedNamespaces.contains(namespace);
    }

    /**
     * Extracts an item registry ID from common VH JSON representations:
     * <ul>
     *   <li>{@code "mod:item"}</li>
     *   <li>{@code {"item": "mod:item"}}</li>
     *   <li>{@code {"id": "mod:item"}}</li>
     *   <li>{@code {"item": {"item": "mod:item"}}} or {@code {"item": {"id": "mod:item"}}}</li>
     * </ul>
     *
     * @param node JSON string or object node
     * @return extracted item ID, or {@code null} if not present
     */
    public static String extractItemId(Object node) {
        if (node instanceof String s) {
            return s;
        }
        if (node instanceof JSONObject obj) {
            Object itemField = obj.opt("item");
            if (itemField instanceof String s) {
                return s;
            }
            if (itemField instanceof JSONObject nested) {
                String nestedId = extractItemId(nested);
                if (nestedId != null) {
                    return nestedId;
                }
            }
            Object idField = obj.opt("id");
            if (idField instanceof String s) {
                return s;
            }
        }
        return null;
    }
}
