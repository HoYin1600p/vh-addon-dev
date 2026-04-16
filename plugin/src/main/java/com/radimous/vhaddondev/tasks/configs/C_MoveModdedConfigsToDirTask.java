package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevExtension;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.util.List;

@DisableCachingByDefault(because = "Moves files")
public class C_MoveModdedConfigsToDirTask extends DefaultTask {
    public C_MoveModdedConfigsToDirTask() {
        this.setDescription("Moves configuration files to the appropriate directories without removing modded items.");
        this.dependsOn("unzipPack");
    }

    @TaskAction
    public void perform() {

        List<String> copyToDirs = getProject().getExtensions().findByType(VhAddonDevExtension.class).getModdedConfigDestinations().get();

        java.nio.file.Path packDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        String overridesDir = getProject().getExtensions().findByType(VhAddonDevExtension.class).getOverridesDir().get();
        java.nio.file.Path overridesConfigDir = packDir.resolve(overridesDir).resolve("config");
        java.nio.file.Path overridesDefaultConfigsDir = packDir.resolve(overridesDir).resolve("defaultconfigs");

        for (String copyToDir : copyToDirs) {
            java.nio.file.Path runConfigDir = getProject().getProjectDir().toPath().resolve(copyToDir).resolve("config");
            java.nio.file.Path runDefaultConfigsDir = getProject().getProjectDir().toPath().resolve(copyToDir).resolve("defaultconfigs");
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

}
