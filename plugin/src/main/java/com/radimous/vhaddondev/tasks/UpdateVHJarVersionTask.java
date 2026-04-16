package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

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
            System.out.println("Could not find VhAddonDevExtension. Make sure the plugin is applied correctly.");
            return;
        }
        String vhVersion = extension.getVhVersion().get();
        String vhJarVersionPropName = extension.getVhJarVersionPropName().get();
        String metadataProvider = extension.getMetadataProvider().get();
        String fileId = GetVersionInfoTask.getInfo(vhVersion, metadataProvider).getString("vault_hunters_version");
        java.nio.file.Path gradlePropertiesPath = getProject().getProjectDir().toPath().resolve("gradle.properties");
        try {
            boolean updated = false;
            java.util.List<String> lines = java.nio.file.Files.readAllLines(gradlePropertiesPath);
            java.util.List<String> updatedLines = new java.util.ArrayList<>();
            for (String line : lines) {
                if (line.startsWith(vhJarVersionPropName + "=")) {
                    updatedLines.add(vhJarVersionPropName + "=" + fileId);
                    updated = true;
                } else {
                    updatedLines.add(line);
                }
            }
            java.nio.file.Files.write(gradlePropertiesPath, updatedLines);
            if (updated) {
                System.out.println("Updated " + vhJarVersionPropName + " in gradle.properties to " + fileId);
            } else {
                System.out.println("Property " + vhJarVersionPropName + " not found in gradle.properties.");
            }
        } catch (Exception e) {
            System.out.println("An error occurred while updating gradle.properties: " + e.getMessage());
        }
    }

}
