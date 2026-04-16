package com.radimous.vhaddondev.tasks.configs;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

@DisableCachingByDefault(because = "Unzips files")
public class B_UnzipPackTask extends DefaultTask {
    public B_UnzipPackTask() {
        this.setDescription("Unzips the downloaded VH pack.");
        this.dependsOn("downloadPackZip");
    }

    @TaskAction
    public void perform() {
        java.nio.file.Path zipPath = getProject().getBuildDir().toPath().resolve("vh-pack.zip");
        java.nio.file.Path outputDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(java.nio.file.Files.newInputStream(zipPath))) {
            java.util.zip.ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                java.nio.file.Path entryPath = outputDir.resolve(entry.getName());
                if (entry.isDirectory()) {
                    java.nio.file.Files.createDirectories(entryPath);
                } else {
                    java.nio.file.Files.createDirectories(entryPath.getParent());
                    java.nio.file.Files.copy(zis, entryPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                zis.closeEntry();
            }
        } catch (Exception e) {
            System.out.println("An error occurred while unzipping the pack: " + e.getMessage());
        }
        getProject().delete(zipPath);
    }

}
