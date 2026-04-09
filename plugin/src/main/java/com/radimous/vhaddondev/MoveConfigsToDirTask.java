package com.radimous.vhaddondev;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;


public class MoveConfigsToDirTask extends DefaultTask {
    public MoveConfigsToDirTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Moves configuration files to the appropriate directories.");
        this.dependsOn("removeModdedItems");
    }

    @TaskAction
    public void perform() {
       // move the files in build/pack/overrides/config to run/config and build/pack/overrides/defaultconfigs to run/defaultconfigs
        java.nio.file.Path packDir = getProject().getBuildDir().toPath().resolve("pack");
        java.nio.file.Path overridesConfigDir = packDir.resolve("overrides/config");
        java.nio.file.Path overridesDefaultConfigsDir = packDir.resolve("overrides/defaultconfigs");
        java.nio.file.Path runConfigDir = getProject().getProjectDir().toPath().resolve("run/config");
        java.nio.file.Path runDefaultConfigsDir = getProject().getProjectDir().toPath().resolve("run/defaultconfigs");
        try {
            if (java.nio.file.Files.exists(overridesConfigDir)) {
                java.nio.file.Files.createDirectories(runConfigDir);
                java.nio.file.Files.walk(overridesConfigDir).forEach(source -> {
                    try {
                        java.nio.file.Path destination = runConfigDir.resolve(overridesConfigDir.relativize(source));
                        if (java.nio.file.Files.isDirectory(source)) {
                            java.nio.file.Files.createDirectories(destination);
                        } else {
                            java.nio.file.Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (Exception e) {
                        System.out.println("An error occurred while moving config files: " + e.getMessage());
                    }
                });
            }
            if (java.nio.file.Files.exists(overridesDefaultConfigsDir)) {
                java.nio.file.Files.createDirectories(runDefaultConfigsDir);
                java.nio.file.Files.walk(overridesDefaultConfigsDir).forEach(source -> {
                    try {
                        java.nio.file.Path destination = runDefaultConfigsDir.resolve(overridesDefaultConfigsDir.relativize(source));
                        if (java.nio.file.Files.isDirectory(source)) {
                            java.nio.file.Files.createDirectories(destination);
                        } else {
                            java.nio.file.Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (Exception e) {
                        System.out.println("An error occurred while moving default config files: " + e.getMessage());
                    }
                });
            }
        } catch (Exception e) {
            System.out.println("An error occurred while moving config files: " + e.getMessage());
        }
    }

}
