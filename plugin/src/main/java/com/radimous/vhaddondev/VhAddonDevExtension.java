package com.radimous.vhaddondev;

import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;

/**
 * Gradle extension ({@code vhaddon { ... }}) configuring Vault Hunters config synchronization
 * and version updates for both regular VH3 and VH3 Remastered.
 */
public abstract class VhAddonDevExtension {
    /**
     * Target Vault Hunters version.
     * Accepts {@code "latest-remastered"}, {@code "latest"}, {@code "latest-regular"},
     * or any specific version string such as {@code "3.22.3"}, {@code "3.21.7"}, or {@code "remastered-4.0.3"}.
     * Defaults to {@code "latest-remastered"}.
     *
     * @return property holding the configured VH version or alias
     */
    public abstract Property<String> getVhVersion();

    /**
     * Custom modpack zip URL to use instead of resolving one from {@link #getVhVersion()}.
     * Defaults to unset ({@code null}).
     *
     * @return property holding an optional custom modpack zip URL
     */
    public abstract Property<String> getZipUrl();

    /**
     * Optional local config source path (either a local {@code .minecraft} / Prism instance folder
     * containing {@code config/the_vault} or a local modpack {@code .zip} file).
     * When set (or supplied via {@code -Pvhaddon.localConfigSource=...}), remote downloads are skipped.
     *
     * @return property holding an optional local directory or zip file path
     */
    public abstract Property<String> getLocalConfigSource();

    /**
     * Name of the property in {@code gradle.properties} updated by {@code updateVHJarVersion}.
     * Defaults to {@code "vault_hunters_version"}.
     *
     * @return property holding the target Gradle property name
     */
    public abstract Property<String> getVhJarVersionPropName();

    /**
     * Optional map of {@code gradle.properties} property names to VH version aliases/strings
     * (for example {@code [vault_hunters_remastered_version: "latest-remastered", vault_hunters_regular_version: "latest-regular"]}).
     * When non-empty, {@code updateVHJarVersion} updates every configured property in one pass.
     *
     * @return map property of Gradle property names to VH version strings
     */
    public abstract MapProperty<String, String> getVhVersionProperties();

    /**
     * Target {@code gradle.properties} file modified by {@code updateVHJarVersion}.
     * Defaults to {@code rootProject/gradle.properties}.
     *
     * @return regular file property pointing to {@code gradle.properties}
     */
    public abstract RegularFileProperty getGradlePropertiesFile();

    /**
     * Destination directories (relative to the project directory) that receive sanitized configs.
     * Defaults to {@code ["run"]}.
     *
     * @return list property of destination directory paths
     */
    public abstract ListProperty<String> getConfigDestinations();

    /**
     * Destination directories (relative to the project directory) that receive unsanitized configs
     * before modded items are removed (useful for datagen).
     * Defaults to {@code []}.
     *
     * @return list property of modded destination directory paths
     */
    public abstract ListProperty<String> getModdedConfigDestinations();

    /**
     * Base URL of the version metadata provider exposing {@code /info.json} and {@code /versions/<version>.json}.
     * Defaults to {@code "https://radimous.github.io/vh-version-metadata/"}.
     *
     * @return property holding the metadata provider base URL
     */
    public abstract Property<String> getMetadataProvider();

    /**
     * Overrides directory inside the modpack zip.
     * Defaults to {@code "overrides"}.
     *
     * @return property holding the zip overrides directory prefix
     */
    public abstract Property<String> getOverridesDir();

    /**
     * Item/enchantment/block namespaces retained when sanitizing modded entries from configs.
     * Defaults to {@code ["minecraft", "the_vault"]}.
     *
     * @return list property of allowed namespaces
     */
    public abstract ListProperty<String> getAllowedItemNamespaces();

    /**
     * Whether downloaded modpack zips are cached in the Gradle user home cache directory.
     * Defaults to {@code true}.
     *
     * @return property controlling download caching
     */
    public abstract Property<Boolean> getCacheDownloads();

    /**
     * Whether plain {@code http://} URLs to non-loopback hosts are permitted.
     * Defaults to {@code false} (HTTPS required).
     *
     * @return property controlling plain HTTP opt-in
     */
    public abstract Property<Boolean> getAllowInsecureHttp();

    /**
     * Whether sanitizer errors should be logged and skipped instead of failing the build.
     * Defaults to {@code false} (fail fast on malformed/unexpected config errors).
     *
     * @return property controlling lenient sanitizer error handling
     */
    public abstract Property<Boolean> getLenientSanitize();

    /**
     * Whether {@code <destination>/config/the_vault} is wiped cleanly before copying new configs,
     * preventing stale files from older VH versions from persisting across updates.
     * Defaults to {@code true}.
     *
     * @return property controlling stale Vault config cleanup before copy
     */
    public abstract Property<Boolean> getCleanDestinationVaultConfigs();

    /**
     * Whether {@code defaultconfigs} are copied when present in the pack or local source.
     * Missing {@code defaultconfigs} directories are skipped cleanly instead of failing.
     * Defaults to {@code true}.
     *
     * @return property controlling whether {@code defaultconfigs} are copied
     */
    public abstract Property<Boolean> getCopyDefaultConfigs();

    /**
     * Whether only {@code config/the_vault} should be copied into destinations instead of all mod configs.
     * Defaults to {@code false} (preserves upstream behavior of copying {@code config/**}).
     *
     * @return property controlling Vault-only copy mode
     */
    public abstract Property<Boolean> getOnlyVaultConfigs();

    /**
     * Whether {@code deleteVaultConfigs} deletes all of {@code <dest>/config} and {@code <dest>/defaultconfigs}
     * (legacy behavior) instead of only {@code <dest>/config/the_vault}.
     * Defaults to {@code false} (safe Vault-only deletion).
     *
     * @return property controlling destructive delete scope
     */
    public abstract Property<Boolean> getDeleteAllConfigs();
}
