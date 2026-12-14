package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.util.PathSafety;
import org.gradle.api.GradleException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Shared destination-copy logic for {@link C_MoveModdedConfigsToDirTask} and {@link E_MoveConfigsToDirTask}.
 */
final class ConfigCopySupport {
    private ConfigCopySupport() {
    }

    static void copyStagedToDestinations(
            Path projectDir,
            Path stagedDir,
            List<String> destinations,
            boolean cleanVaultConfigs,
            boolean copyDefaultConfigs,
            boolean onlyVaultConfigs
    ) {
        if (destinations.isEmpty()) {
            return;
        }
        Path stagedConfigDir = stagedDir.resolve("config");
        if (!Files.isDirectory(stagedConfigDir)) {
            throw new GradleException("Staged config directory does not exist: " + stagedConfigDir);
        }
        Path stagedVaultDir = stagedConfigDir.resolve("the_vault");
        Path stagedDefaultDir = stagedDir.resolve("defaultconfigs");

        for (String dest : destinations) {
            Path destDir = PathSafety.resolveInside(projectDir, dest);
            try {
                if (cleanVaultConfigs) {
                    PathSafety.deleteRecursively(destDir.resolve("config/the_vault"));
                }

                int copied = 0;
                if (onlyVaultConfigs) {
                    if (!Files.isDirectory(stagedVaultDir)) {
                        throw new GradleException("Staged config/the_vault directory does not exist: " + stagedVaultDir);
                    }
                    copied += PathSafety.copyDirectory(stagedVaultDir, destDir.resolve("config/the_vault"));
                } else {
                    copied += PathSafety.copyDirectory(stagedConfigDir, destDir.resolve("config"));
                }

                if (copyDefaultConfigs && Files.isDirectory(stagedDefaultDir)) {
                    copied += PathSafety.copyDirectory(stagedDefaultDir, destDir.resolve("defaultconfigs"));
                }

                VhAddonDevPlugin.LOGGER.lifecycle("Copied {} config files to {}", copied, dest);
            } catch (IOException e) {
                throw new GradleException("Failed copying configs to '" + dest + "': " + e.getMessage(), e);
            }
        }
    }
}
