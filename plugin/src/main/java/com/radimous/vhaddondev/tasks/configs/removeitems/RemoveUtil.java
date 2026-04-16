package com.radimous.vhaddondev.tasks.configs.removeitems;

import java.util.Set;

public class RemoveUtil {

    public static boolean isModdedItem(String itemId, Set<String> allowedNamespaces) {
        String[] parts = itemId.split(":");
        if (parts.length != 2) {
            return false; // vanilla doesn't have namespaces, so if it doesn't have one, it's not modded
        }
        String namespace = parts[0];
        return !allowedNamespaces.contains(namespace);
    }
}
