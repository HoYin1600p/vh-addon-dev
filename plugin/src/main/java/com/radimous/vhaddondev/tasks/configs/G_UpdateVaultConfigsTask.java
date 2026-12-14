package com.radimous.vhaddondev.tasks.configs;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * Entry-point lifecycle task that downloads/stages, sanitizes, installs, and cleans up
 * Vault Hunters configuration files for both regular VH3 and VH3 Remastered.
 */
@DisableCachingByDefault(because = "Orchestrates Vault config update chain")
public class G_UpdateVaultConfigsTask extends DefaultTask {
    /**
     * Creates the task in the {@code vh-addon-dev} task group and depends on {@code deletePackFiles}.
     */
    public G_UpdateVaultConfigsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Updates Vault configs in destination directories from the configured pack or local source.");
        this.dependsOn("deletePackFiles");
    }

    /**
     * Marker action; all work is executed by the task dependency chain.
     */
    @TaskAction
    public void perform() {
        // Real logic executes in the task dependency chain.
    }
}
