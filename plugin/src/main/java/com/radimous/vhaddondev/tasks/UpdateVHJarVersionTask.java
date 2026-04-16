package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Files;
import java.util.List;

@DisableCachingByDefault(because = "Updates files")
public class UpdateVHJarVersionTask extends DefaultTask {
    public UpdateVHJarVersionTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Updates file ID in gradle.properties to match the VH version specified in the extension.");
    }

    @TaskAction
    public void perform() {
        VhAddonDevExtension extension = getProject().getExtensions().findByType(VhAddonDevExtension.class);
        if (extension == null) {
            throw new RuntimeException("Could not find VhAddonDevExtension. Make sure the plugin is applied correctly.");
        }
        String vhVersion = extension.getVhVersion().get();
        String vhJarVersionPropName = extension.getVhJarVersionPropName().get();
        String metadataProvider = extension.getMetadataProvider().get();
        String fileId = GetVersionInfoTask.getInfo(vhVersion, metadataProvider).getString("vault_hunters_version");
        java.nio.file.Path gradlePropertiesPath = getProject().getProjectDir().toPath().resolve("gradle.properties");
        try {
            boolean updated = false;
            List<String> lines = Files.readAllLines(gradlePropertiesPath);
            List<String> updatedLines = new java.util.ArrayList<>();
            for (String line : lines) {
                if (line.startsWith(vhJarVersionPropName + "=")) {
                    updatedLines.add(vhJarVersionPropName + "=" + fileId);
                    updated = true;
                } else {
                    updatedLines.add(line);
                }
            }
            Files.write(gradlePropertiesPath, updatedLines);
            if (updated) {
                VhAddonDevPlugin.LOGGER.lifecycle("Updated {} in gradle.properties to {}", vhJarVersionPropName, fileId);
            } else {
                throw new RuntimeException("Could not find property " + vhJarVersionPropName + " in gradle.properties");
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while updating gradle.properties", e);
        }
    }

}
