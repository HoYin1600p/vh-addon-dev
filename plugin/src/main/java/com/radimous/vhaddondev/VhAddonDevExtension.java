package com.radimous.vhaddondev;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

public abstract class VhAddonDevExtension {
    public abstract Property<String> getVhVersion();
    public abstract Property<String> getZipUrl();
    public abstract Property<String> getVhJarVersionPropName();
    public abstract ListProperty<String> getConfigDestinations();
    public abstract ListProperty<String> getModdedConfigDestinations();
    public abstract Property<String> getMetadataProvider();
    public abstract Property<String> getOverridesDir();
    public abstract ListProperty<String> getAllowedItemNamespaces();
}