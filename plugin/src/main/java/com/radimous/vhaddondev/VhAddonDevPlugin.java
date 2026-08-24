package com.radimous.vhaddondev;

import com.radimous.vhaddondev.tasks.*;
import com.radimous.vhaddondev.tasks.configs.*;
import org.gradle.api.Project;
import org.gradle.api.Plugin;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;


import java.util.List;


public class VhAddonDevPlugin implements Plugin<Project> {
    public static final Logger LOGGER = Logging.getLogger("VH-Addon-Dev");
    public void apply(Project project) {
        var extension = project.getExtensions().create("vhaddon", VhAddonDevExtension.class);
        extension.getVhVersion().convention("latest-remastered");
        extension.getVhJarVersionPropName().convention("vault_hunters_version");
        extension.getConfigDestinations().convention(List.of("run"));
        extension.getModdedConfigDestinations().convention(List.of());
        extension.getMetadataProvider().convention("https://radimous.github.io/vh-version-metadata/");
        extension.getOverridesDir().convention("overrides");
        extension.getAllowedItemNamespaces().convention(List.of("minecraft", "the_vault"));

        project.getTasks().register("printAvailableVersions", PrintAvailableVersionsTask.class);
        project.getTasks().register("getVersionInfo", GetVersionInfoTask.class);
        project.getTasks().register("updateVHJarVersion", UpdateVHJarVersionTask.class);
        project.getTasks().register("deleteVaultConfigs", DeleteVaultConfigsTask.class);

        project.getTasks().register("downloadPackZip", A_DownloadPackZipTask.class);
        project.getTasks().register("unzipPack", B_UnzipPackTask.class);
        project.getTasks().register("moveModdedConfigs", C_MoveModdedConfigsToDirTask.class);
        project.getTasks().register("removeModdedItems", D_RemoveModdedItemsTask.class);
        project.getTasks().register("moveConfigs", E_MoveConfigsToDirTask.class);
        project.getTasks().register("deletePackFiles", F_DeletePackFilesTask.class);
        project.getTasks().register("updateVaultConfigs", G_UpdateVaultConfigsTask.class);
    }
}
