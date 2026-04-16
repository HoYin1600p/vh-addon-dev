package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Files;
import java.nio.file.Path;

@DisableCachingByDefault(because = "Deletes files")
public class F_DeletePackFilesTask extends DefaultTask {
    public F_DeletePackFilesTask() {
        this.setDescription("Deletes the zipped and unzipped pack files from the build directory.");
        this.dependsOn("moveConfigs");
    }

    @TaskAction
    public void perform() {
        Path zipPath = getProject().getBuildDir().toPath().resolve("vh-pack.zip");
        Path outputDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        try {
            if (Files.exists(zipPath)) {
                Files.delete(zipPath);
            }
            if (Files.exists(outputDir)) {
                Files.walk(outputDir)
                        .sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                Files.delete(path);
                            } catch (Exception e) {
                                VhAddonDevPlugin.LOGGER.error("An error occurred while deleting pack files: {}", e.getMessage());
                            }
                        });
            }
        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error("An error occurred while deleting pack files: {}", e.getMessage());
        }
    }

}
