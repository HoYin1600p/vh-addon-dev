package com.radimous.vhaddondev;

import org.gradle.api.provider.Property;
import org.jetbrains.annotations.NotNull;

public abstract class VhAddonDevExtension {
    public abstract Property<String> getVhVersion();
    public abstract Property<String> getZipUrl();
}