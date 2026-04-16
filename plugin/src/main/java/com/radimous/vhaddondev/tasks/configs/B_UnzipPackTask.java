package com.radimous.vhaddondev.tasks.configs;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Files;
import java.nio.file.Path;

@DisableCachingByDefault(because = "Unzips files")
public class B_UnzipPackTask extends DefaultTask {
    public B_UnzipPackTask() {
        this.setDescription("Unzips the downloaded VH pack.");
        this.dependsOn("downloadPackZip");
    }

    @TaskAction
    public void perform() {
        Path zipPath = getProject().getBuildDir().toPath().resolve("vh-pack.zip");
        Path outputDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(Files.newInputStream(zipPath))) {
            java.util.zip.ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path entryPath = outputDir.resolve(entry.getName());
                if (entry.isDirectory()) {
                    Files.createDirectories(entryPath);
                } else {
                    Files.createDirectories(entryPath.getParent());
                    Files.copy(zis, entryPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                zis.closeEntry();
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while unzipping the pack", e);
        }
        getProject().delete(zipPath);
    }

}
