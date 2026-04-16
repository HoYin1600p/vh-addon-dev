package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevExtension;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Files;
import java.nio.file.Path;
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

        Path packDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        String overridesDir = getProject().getExtensions().findByType(VhAddonDevExtension.class).getOverridesDir().get();
        Path overridesConfigDir = packDir.resolve(overridesDir).resolve("config");
        Path overridesDefaultConfigsDir = packDir.resolve(overridesDir).resolve("defaultconfigs");

        for (String copyToDir : copyToDirs) {
            Path runConfigDir = getProject().getProjectDir().toPath().resolve(copyToDir).resolve("config");
            Path runDefaultConfigsDir = getProject().getProjectDir().toPath().resolve(copyToDir).resolve("defaultconfigs");
            try {
                if (Files.exists(overridesConfigDir)) {
                    Files.createDirectories(runConfigDir);
                    Files.walk(overridesConfigDir).forEach(source -> {
                        try {
                            Path destination = runConfigDir.resolve(overridesConfigDir.relativize(source));
                            if (Files.isDirectory(source)) {
                                Files.createDirectories(destination);
                            } else {
                                Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            }
                        } catch (Exception e) {
                            throw new RuntimeException("An error occurred while moving config files: " , e);
                        }
                    });
                }
                if (Files.exists(overridesDefaultConfigsDir)) {
                    Files.createDirectories(runDefaultConfigsDir);
                    Files.walk(overridesDefaultConfigsDir).forEach(source -> {
                        try {
                            Path destination = runDefaultConfigsDir.resolve(overridesDefaultConfigsDir.relativize(source));
                            if (Files.isDirectory(source)) {
                                Files.createDirectories(destination);
                            } else {
                                Files.copy(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                            }
                        } catch (Exception e) {
                            throw new RuntimeException("An error occurred while moving default config files: ", e);
                        }
                    });
                }
            } catch (Exception e) {
                throw new RuntimeException("An error occurred while moving config files: ", e);
            }
        }
    }

}
