package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@DisableCachingByDefault(because = "Deletes files")
public class DeleteVaultConfigsTask extends DefaultTask {
    public DeleteVaultConfigsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Deletes existing vault config files from the specified destination directories.");
    }

    @TaskAction
    public void perform() {

        List<String> moddedDirs = getProject().getExtensions().findByType(VhAddonDevExtension.class).getModdedConfigDestinations().get();
        List<String> copyToDirs = getProject().getExtensions().findByType(VhAddonDevExtension.class).getConfigDestinations().get();

        List<String> allDirs = new ArrayList<>();
        allDirs.addAll(moddedDirs);
        allDirs.addAll(copyToDirs);

        var configDirs = List.of("config", "defaultconfigs");

        for (String moddedDir : allDirs) {
            for (String configDir : configDirs) {
                Path runConfigDir = getProject().getProjectDir().toPath().resolve(moddedDir).resolve(configDir);
                try {
                    if (Files.exists(runConfigDir)) {
                        Files.walk(runConfigDir)
                            .sorted(Comparator.reverseOrder())
                            .forEach(path -> {
                                try {
                                    Files.delete(path);
                                } catch (Exception e) {
                                    VhAddonDevPlugin.LOGGER.error("An error occurred while deleting modded config files: {}", e.getMessage());
                                }
                            });
                    }
                } catch (Exception e) {
                    VhAddonDevPlugin.LOGGER.error("An error occurred while deleting modded config files: {}", e.getMessage());
                }
            }
        }
    }

}
