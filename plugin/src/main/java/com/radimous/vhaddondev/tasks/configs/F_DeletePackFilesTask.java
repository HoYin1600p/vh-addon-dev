package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.util.PathSafety;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Cleans temporary staging files under {@code build/vh-addon-dev/} after configs are copied
 * (while preserving persistent cached pack zips in the Gradle user home cache).
 */
@DisableCachingByDefault(because = "Deletes temporary staging files")
public abstract class F_DeletePackFilesTask extends DefaultTask {
    /**
     * Temporary working directory under {@code build/vh-addon-dev/}.
     *
     * @return working directory property
     */
    @Internal
    public abstract DirectoryProperty getWorkDir();

    /**
     * Creates the task and wires its dependency on {@code moveConfigs}.
     */
    public F_DeletePackFilesTask() {
        this.setDescription("Deletes temporary staged pack files from the build directory.");
        this.dependsOn("moveConfigs");
    }

    /**
     * Recursively deletes the temporary staging working directory under {@code build/}.
     */
    @TaskAction
    public void perform() {
        Path workDir = getWorkDir().get().getAsFile().toPath();
        try {
            PathSafety.deleteRecursively(workDir);
        } catch (IOException e) {
            throw new GradleException("Failed deleting temporary pack staging directory " + workDir + ": " + e.getMessage(), e);
        }
    }
}
