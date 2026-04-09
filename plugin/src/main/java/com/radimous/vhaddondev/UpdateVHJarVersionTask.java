package com.radimous.vhaddondev;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;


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
        String fileId = GetVersionInfoTask.getInfo(vhVersion).getString("vault_hunters_version");
        java.nio.file.Path gradlePropertiesPath = getProject().getProjectDir().toPath().resolve("gradle.properties");
        try {
            java.util.List<String> lines = java.nio.file.Files.readAllLines(gradlePropertiesPath);
            java.util.List<String> updatedLines = new java.util.ArrayList<>();
            for (String line : lines) {
                if (line.startsWith("vault_hunters_version=")) {
                    updatedLines.add("vault_hunters_version=" + fileId);
                } else {
                    updatedLines.add(line);
                }
            }
            java.nio.file.Files.write(gradlePropertiesPath, updatedLines);
            System.out.println("Updated vhJarVersion in gradle.properties to " + fileId);
        } catch (Exception e) {
            System.out.println("An error occurred while updating gradle.properties: " + e.getMessage());
        }
    }

}
