package com.radimous.vhaddondev.tasks.configs;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

@DisableCachingByDefault(because = "Deletes files")
public class F_DeletePackFilesTask extends DefaultTask {
    public F_DeletePackFilesTask() {
        this.setDescription("Deletes the zipped and unzipped pack files from the build directory.");
        this.dependsOn("moveConfigs");
    }

    @TaskAction
    public void perform() {
        java.nio.file.Path zipPath = getProject().getBuildDir().toPath().resolve("vh-pack.zip");
        java.nio.file.Path outputDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        try {
            if (java.nio.file.Files.exists(zipPath)) {
                java.nio.file.Files.delete(zipPath);
            }
            if (java.nio.file.Files.exists(outputDir)) {
                java.nio.file.Files.walk(outputDir)
                        .sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                java.nio.file.Files.delete(path);
                            } catch (Exception e) {
                                System.out.println("An error occurred while deleting pack files: " + e.getMessage());
                            }
                        });
            }
        } catch (Exception e) {
            System.out.println("An error occurred while deleting pack files: " + e.getMessage());
        }
    }

}
