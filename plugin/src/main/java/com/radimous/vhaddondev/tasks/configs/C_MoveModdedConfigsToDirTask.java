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
        String overridesDirCfg = getProject().getExtensions().findByType(VhAddonDevExtension.class).getOverridesDir().get();
        Path overridesDir = packDir.resolve(overridesDirCfg);
        if (!Files.exists(overridesDir))  {
            throw new IllegalStateException(overridesDir + " doesn't exist");
        }
        List<String> configDirs = List.of("config", "defaultconfigs");

        for (String copyToDir : copyToDirs) {
            for (String configDir : configDirs) {
                Path overridesConfigDir = overridesDir.resolve(configDir);
                Path runConfigDir = getProject().getProjectDir().toPath().resolve(copyToDir).resolve(configDir);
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
                                throw new RuntimeException("An error occurred while moving config files: ", e);
                            }
                        });
                    } else {
                        throw new IllegalStateException(overridesConfigDir + " doesn't exist");
                    }

                } catch (Exception e) {
                    throw new RuntimeException("An error occurred while moving config files: ", e);
                }
            }
        }
    }

}
