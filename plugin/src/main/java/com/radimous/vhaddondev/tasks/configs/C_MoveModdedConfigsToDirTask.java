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
 * Copies unsanitized staged configs to {@code vhaddon.moddedConfigDestinations}
 * before {@code removeModdedItems} runs (useful for datagen or full-pack reference).
 */
@DisableCachingByDefault(because = "Copies unsanitized config files")
public abstract class C_MoveModdedConfigsToDirTask extends DefaultTask {
    /**
     * Project root directory boundary for resolving destinations.
     *
     * @return project directory property
     */
    @Internal
    public abstract DirectoryProperty getProjectDirPath();

    /**
     * Staged config directory populated by {@code unzipPack}.
     *
     * @return staging directory property
     */
    @Internal
    public abstract DirectoryProperty getStagedDir();

    /**
     * Unsanitized destination directories.
     *
     * @return modded config destinations list property
     */
    @Input
    public abstract ListProperty<String> getModdedConfigDestinations();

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
     * Creates the task and wires its dependency on {@code unzipPack}.
     */
    public C_MoveModdedConfigsToDirTask() {
        this.setDescription("Copies configuration files to moddedConfigDestinations before removing modded items.");
        this.dependsOn("unzipPack");
    }

    /**
     * Copies staged unsanitized configs to all configured {@code moddedConfigDestinations}.
     */
    @TaskAction
    public void perform() {
        ConfigCopySupport.copyStagedToDestinations(
                getProjectDirPath().get().getAsFile().toPath(),
                getStagedDir().get().getAsFile().toPath(),
                getModdedConfigDestinations().get(),
                getCleanDestinationVaultConfigs().get(),
                getCopyDefaultConfigs().get(),
                getOnlyVaultConfigs().get()
        );
    }
}
