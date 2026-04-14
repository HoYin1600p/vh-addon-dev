package com.radimous.vhaddondev;

import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

@DisableCachingByDefault(because = "Updates files")
public class UpdateVaultConfigsTask extends DefaultTask {
    public UpdateVaultConfigsTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Updates vault configs in specified destination directories with the ones from the downloaded pack.");
        this.dependsOn("deletePackFiles");
    }

    @TaskAction
    public void perform() {
        // Empty - real logic is in the dependency chain, this task just serves as a marker and to give it a nice name in the task list.
    }
}
