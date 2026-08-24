package com.radimous.vhaddondev;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;


public abstract class VhAddonDevExtension {
    /**
     * version of VH <br>
     * accepts:<br>
     * "latest-remastered" or "latest" - for the latest remastered vh version<br>
     * "latest-regular" - for the latest non-remastered version<br>
     *  specific version like 3.21.4.1 - all versions can be fetched using the printAvailableVersions task<br>
     * "latest-remastered" by default<br>
     */
    public abstract Property<String> getVhVersion();

    /**
     * use custom zip url instead of using one based on the VH version<br>
     * {@code null} by default, which means it will be fetched based on the VH version
     */
    public abstract Property<String> getZipUrl();

    /**
     * the name of the property in gradle.properties that should be updated with the VH version for use in the run configuration<br>
     * "vault_hunters_version" by default
     */
    public abstract Property<String> getVhJarVersionPropName();

    /**
     * list of directories to move the config files to.<br>
     * ["run"] by default
     */
    public abstract ListProperty<String> getConfigDestinations();

    /**
     * list of directories to move config files with modded items to. useful for datagen<br>
     * [] by default
     */
    public abstract ListProperty<String> getModdedConfigDestinations();

    /**
     * use custom metadata provider url instead of the default one (https://radimous.github.io/vh-version-metadata/)<br>
     * custom provider must have /info.json and /versions/[version].json endpoints
     */
    public abstract Property<String> getMetadataProvider();

    /**
     * overrides directory in the pack zip, change if you're not using the cf zip format<br>
     * "overrides" by default
     */
    public abstract Property<String> getOverridesDir();

    /**
     * list of namespaces that will be kept when removing modded items from configs<br>
     * ["minecraft", "the_vault"] by default
     */
    public abstract ListProperty<String> getAllowedItemNamespaces();
}