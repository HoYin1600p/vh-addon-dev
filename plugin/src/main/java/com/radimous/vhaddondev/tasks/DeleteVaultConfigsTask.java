package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.util.PathSafety;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Deletes Vault Hunters config files from configured destination directories.
 * By default deletes only {@code <dest>/config/the_vault} (protecting Forge, JEI, and addon configs);
 * set {@code vhaddon.deleteAllConfigs = true} to wipe all of {@code <dest>/config} and {@code <dest>/defaultconfigs}.
 */
@DisableCachingByDefault(because = "Deletes files")
public abstract class DeleteVaultConfigsTask extends DefaultTask {
    /**
     * Project root directory boundary for validating destinations.
     *
     * @return project directory property
     */
    @Internal
    public abstract DirectoryProperty getProjectDirPath();

    /**
     * Sanitized config destination directories.
     *
     * @return config destinations list property
     */
    @Input
    public abstract ListProperty<String> getConfigDestinations();

    /**
     * Unsanitized (modded) config destination directories.
     *
     * @return modded config destinations list property
     */
    @Input
    public abstract ListProperty<String> getModdedConfigDestinations();

    /**
     * When {@code true}, deletes all of {@code config/} and {@code defaultconfigs/};
     * when {@code false} (default), deletes only {@code config/the_vault}.
     *
     * @return delete-all flag property
     */
    @Input
    public abstract Property<Boolean> getDeleteAllConfigs();

    /**
     * Creates the task in the {@code vh-addon-dev} task group.
     */
    public DeleteVaultConfigsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Deletes existing Vault config files from configured destination directories.");
    }

    /**
     * Deletes Vault config trees within {@code projectDir}, failing on path escapes or deletion errors.
     */
    @TaskAction
    public void perform() {
        Path projectDir = getProjectDirPath().get().getAsFile().toPath();
        Set<String> allDirs = new LinkedHashSet<>();
        allDirs.addAll(getModdedConfigDestinations().get());
        allDirs.addAll(getConfigDestinations().get());

        boolean deleteAll = getDeleteAllConfigs().get();
        List<String> relativeTargets = deleteAll
                ? List.of("config", "defaultconfigs")
                : List.of("config/the_vault");

        for (String dest : allDirs) {
            Path destDir = PathSafety.resolveInside(projectDir, dest);
            for (String relTarget : relativeTargets) {
                Path target = destDir.resolve(relTarget);
                try {
                    if (Files.exists(target)) {
                        PathSafety.deleteRecursively(target);
                        VhAddonDevPlugin.LOGGER.lifecycle("Deleted {}", projectDir.relativize(target));
                    }
                } catch (IOException e) {
                    throw new GradleException("Failed to delete " + target + ": " + e.getMessage(), e);
                }
            }
        }
    }
}
