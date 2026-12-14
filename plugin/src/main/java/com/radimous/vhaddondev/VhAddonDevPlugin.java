package com.radimous.vhaddondev;

import com.radimous.vhaddondev.tasks.DeleteVaultConfigsTask;
import com.radimous.vhaddondev.tasks.GetVersionInfoTask;
import com.radimous.vhaddondev.tasks.PrintAvailableVersionsTask;
import com.radimous.vhaddondev.tasks.ReportModdedConfigsTask;
import com.radimous.vhaddondev.tasks.UpdateVHJarVersionTask;
import com.radimous.vhaddondev.tasks.configs.A_DownloadPackZipTask;
import com.radimous.vhaddondev.tasks.configs.B_UnzipPackTask;
import com.radimous.vhaddondev.tasks.configs.C_MoveModdedConfigsToDirTask;
import com.radimous.vhaddondev.tasks.configs.D_RemoveModdedItemsTask;
import com.radimous.vhaddondev.tasks.configs.E_MoveConfigsToDirTask;
import com.radimous.vhaddondev.tasks.configs.F_DeletePackFilesTask;
import com.radimous.vhaddondev.tasks.configs.G_UpdateVaultConfigsTask;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.file.Directory;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;
import org.gradle.api.provider.Provider;

import java.io.File;
import java.util.List;
import java.util.Map;

/**
 * Gradle plugin providing Vault Hunters config synchronization, modded-entry sanitization,
 * auditing, and version-property updates for both regular VH3 and VH3 Remastered.
 */
public class VhAddonDevPlugin implements Plugin<Project> {
    /**
     * Shared plugin logger.
     */
    public static final Logger LOGGER = Logging.getLogger("VH-Addon-Dev");

    /**
     * Applies the {@code vhaddon} extension and registers all configuration-cache-safe tasks.
     *
     * @param project target Gradle project
     */
    @Override
    public void apply(Project project) {
        VhAddonDevExtension extension = project.getExtensions().create("vhaddon", VhAddonDevExtension.class);
        extension.getVhVersion().convention("latest-remastered");
        extension.getVhJarVersionPropName().convention("vault_hunters_version");
        extension.getVhVersionProperties().convention(Map.of());
        extension.getGradlePropertiesFile().convention(
                project.getRootProject().getLayout().getProjectDirectory().file("gradle.properties"));
        extension.getConfigDestinations().convention(List.of("run"));
        extension.getModdedConfigDestinations().convention(List.of());
        extension.getMetadataProvider().convention("https://radimous.github.io/vh-version-metadata/");
        extension.getOverridesDir().convention("overrides");
        extension.getAllowedItemNamespaces().convention(List.of("minecraft", "the_vault"));
        extension.getCacheDownloads().convention(true);
        extension.getAllowInsecureHttp().convention(false);
        extension.getLenientSanitize().convention(false);
        extension.getCleanDestinationVaultConfigs().convention(true);
        extension.getCopyDefaultConfigs().convention(true);
        extension.getDeleteAllConfigs().convention(false);
        extension.getLocalConfigSource().convention(
                project.getProviders().gradleProperty("vhaddon.localConfigSource"));
        extension.getOnlyVaultConfigs().convention(
                extension.getLocalConfigSource().map(s -> !s.isBlank()).orElse(false));

        Provider<Directory> workDir = project.getLayout().getBuildDirectory().dir("vh-addon-dev");
        Provider<Directory> stagedDir = workDir.map(d -> d.dir("staged"));
        File gradleCacheDir = new File(project.getGradle().getGradleUserHomeDir(), "caches/vh-addon-dev");
        Directory projectDir = project.getLayout().getProjectDirectory();

        project.getTasks().register("printAvailableVersions", PrintAvailableVersionsTask.class, task -> {
            task.getMetadataProvider().set(extension.getMetadataProvider());
            task.getAllowInsecureHttp().set(extension.getAllowInsecureHttp());
        });

        project.getTasks().register("getVersionInfo", GetVersionInfoTask.class, task -> {
            task.getVhVersion().set(extension.getVhVersion());
            task.getMetadataProvider().set(extension.getMetadataProvider());
            task.getAllowInsecureHttp().set(extension.getAllowInsecureHttp());
        });

        project.getTasks().register("updateVHJarVersion", UpdateVHJarVersionTask.class, task -> {
            task.getVhVersion().set(extension.getVhVersion());
            task.getVhJarVersionPropName().set(extension.getVhJarVersionPropName());
            task.getVhVersionProperties().set(extension.getVhVersionProperties());
            task.getMetadataProvider().set(extension.getMetadataProvider());
            task.getAllowInsecureHttp().set(extension.getAllowInsecureHttp());
            task.getGradlePropertiesFile().set(extension.getGradlePropertiesFile());
        });

        project.getTasks().register("deleteVaultConfigs", DeleteVaultConfigsTask.class, task -> {
            task.getProjectDirPath().set(projectDir);
            task.getConfigDestinations().set(extension.getConfigDestinations());
            task.getModdedConfigDestinations().set(extension.getModdedConfigDestinations());
            task.getDeleteAllConfigs().set(extension.getDeleteAllConfigs());
        });

        project.getTasks().register("reportModdedConfigs", ReportModdedConfigsTask.class, task -> {
            task.getProjectDirPath().set(projectDir);
            task.getConfigDestinations().set(extension.getConfigDestinations());
            task.getLocalConfigSource().set(extension.getLocalConfigSource());
            task.getAllowedItemNamespaces().set(extension.getAllowedItemNamespaces());
        });

        var downloadTask = project.getTasks().register("downloadPackZip", A_DownloadPackZipTask.class, task -> {
            task.getProjectDirPath().set(projectDir);
            task.getVhVersion().set(extension.getVhVersion());
            task.getZipUrl().set(extension.getZipUrl());
            task.getLocalConfigSource().set(extension.getLocalConfigSource());
            task.getMetadataProvider().set(extension.getMetadataProvider());
            task.getCacheDownloads().set(extension.getCacheDownloads());
            task.getAllowInsecureHttp().set(extension.getAllowInsecureHttp());
            task.getCacheDir().set(gradleCacheDir);
            task.getWorkDir().set(workDir);
            task.getResolvedSourceFile().set(workDir.map(d -> d.file("resolved-source.txt")));
        });

        project.getTasks().register("unzipPack", B_UnzipPackTask.class, task -> {
            task.getOverridesDir().set(extension.getOverridesDir());
            task.getCopyDefaultConfigs().set(extension.getCopyDefaultConfigs());
            task.getResolvedSourceFile().set(downloadTask.flatMap(A_DownloadPackZipTask::getResolvedSourceFile));
            task.getStagedDir().set(stagedDir);
        });

        project.getTasks().register("moveModdedConfigs", C_MoveModdedConfigsToDirTask.class, task -> {
            task.getProjectDirPath().set(projectDir);
            task.getStagedDir().set(stagedDir);
            task.getModdedConfigDestinations().set(extension.getModdedConfigDestinations());
            task.getCleanDestinationVaultConfigs().set(extension.getCleanDestinationVaultConfigs());
            task.getCopyDefaultConfigs().set(extension.getCopyDefaultConfigs());
            task.getOnlyVaultConfigs().set(extension.getOnlyVaultConfigs());
        });

        project.getTasks().register("removeModdedItems", D_RemoveModdedItemsTask.class, task -> {
            task.getStagedDir().set(stagedDir);
            task.getAllowedItemNamespaces().set(extension.getAllowedItemNamespaces());
            task.getLenientSanitize().set(extension.getLenientSanitize());
        });

        project.getTasks().register("moveConfigs", E_MoveConfigsToDirTask.class, task -> {
            task.getProjectDirPath().set(projectDir);
            task.getStagedDir().set(stagedDir);
            task.getConfigDestinations().set(extension.getConfigDestinations());
            task.getCleanDestinationVaultConfigs().set(extension.getCleanDestinationVaultConfigs());
            task.getCopyDefaultConfigs().set(extension.getCopyDefaultConfigs());
            task.getOnlyVaultConfigs().set(extension.getOnlyVaultConfigs());
        });

        project.getTasks().register("deletePackFiles", F_DeletePackFilesTask.class, task -> {
            task.getWorkDir().set(workDir);
        });

        project.getTasks().register("updateVaultConfigs", G_UpdateVaultConfigsTask.class);
    }
}
