package com.radimous.vhaddondev.tasks.configs;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.VhAddonDevPlugin;
import com.radimous.vhaddondev.tasks.configs.removeitems.*;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

@DisableCachingByDefault(because = "Modifies config files, not worth caching")
public class D_RemoveModdedItemsTask extends DefaultTask {
    public D_RemoveModdedItemsTask() {
        this.setDescription("Removes modded items from configs");
        this.dependsOn("moveModdedConfigs");
    }

    @TaskAction
    public void perform() {

        Path packDir = getProject().getBuildDir().toPath().resolve("vh-pack-unzipped");
        String overridesDir = getProject().getExtensions().findByType(VhAddonDevExtension.class).getOverridesDir().get();
        Set<String> allowedNamespaces = Set.copyOf(getProject().getExtensions().findByType(VhAddonDevExtension.class).getAllowedItemNamespaces().get());
        try {
            Path configDir = packDir.resolve(overridesDir).resolve("config");
            if (!Files.exists(configDir))  {
                throw new IllegalStateException(overridesDir + " doesn't exist");
            }
            Altar.removeModded(configDir.resolve("the_vault/vault_altar/vault_altar_ingredients.json"), allowedNamespaces);
            Enchantments.removeModded(configDir.resolve("the_vault/gear_enchantment.json"), allowedNamespaces);
            Paxel.removeModded(configDir.resolve("the_vault/paxel.json"), allowedNamespaces);
            ShopPedestal.removeModded(configDir.resolve("config/the_vault/omega_shop_pedestal.json"), allowedNamespaces);
            ShopPedestal.removeModded(configDir.resolve("the_vault/spooky_shop_pedestal.json"), allowedNamespaces);
            Spirit.removeModded(configDir.resolve("the_vault/spirit.json"), allowedNamespaces);
        } catch (Exception e) {
            VhAddonDevPlugin.LOGGER.error("An error occurred while processing config files: {}", e.getMessage(), e);
        }
    }
}

