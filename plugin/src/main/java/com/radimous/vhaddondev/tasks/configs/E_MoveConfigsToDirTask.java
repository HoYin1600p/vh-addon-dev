package com.radimous.vhaddondev.tasks.configs;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * Copies sanitized staged Vault configs to {@code vhaddon.configDestinations},
 * cleanly replacing {@code config/the_vault} so stale files from older VH versions do not linger.
 */
@DisableCachingByDefault(because = "Copies sanitized config files")
public abstract class E_MoveConfigsToDirTask extends DefaultTask {
    /**
     * Project root directory boundary for resolving destinations.
     *
     * @return project directory property
     */
    @Internal
    public abstract DirectoryProperty getProjectDirPath();

    /**
     * Staged config directory sanitized by {@code removeModdedItems}.
     *
     * @return staging directory property
     */
    @Internal
    public abstract DirectoryProperty getStagedDir();

    /**
     * Sanitized destination directories.
     *
     * @return config destinations list property
     */
    @Input
    public abstract ListProperty<String> getConfigDestinations();

    /**
     * Whether {@code <dest>/config/the_vault} is replaced cleanly before copying.
     *
     * @return clean destination Vault configs property
     */
    @Input
    public abstract Property<Boolean> getCleanDestinationVaultConfigs();

    /**
     * Whether {@code defaultconfigs} are copied when present.
     *
     * @return copy defaultconfigs flag property
     */
    @Input
    public abstract Property<Boolean> getCopyDefaultConfigs();

    /**
     * Whether only {@code config/the_vault} is copied.
     *
     * @return only Vault configs flag property
     */
    @Input
    public abstract Property<Boolean> getOnlyVaultConfigs();

    /**
     * Creates the task and wires its dependency on {@code removeModdedItems}.
     */
    public E_MoveConfigsToDirTask() {
        this.setDescription("Copies sanitized configuration files to configured destination directories.");
        this.dependsOn("removeModdedItems");
    }

    /**
     * Copies sanitized staged configs to all configured {@code configDestinations}.
     */
    @TaskAction
    public void perform() {
        ConfigCopySupport.copyStagedToDestinations(
                getProjectDirPath().get().getAsFile().toPath(),
                getStagedDir().get().getAsFile().toPath(),
                getConfigDestinations().get(),
                getCleanDestinationVaultConfigs().get(),
                getCopyDefaultConfigs().get(),
                getOnlyVaultConfigs().get()
        );
    }
}
