this adds task for vault hunters config management

main feature is the `updateVaultConfigs` task
 - automatically fetches configs
 - removes modded items from them (they are not accessible in developer environment)
 - moves this sanitized config to the run directory

second feature is updating the jar dependency version using `updateVHJarVersion`
 - running this task will update the version property in `gradle.properties` based on your vhVersion config

if you want to see which config files and fileids this plugin will update to you can use the `getVersionInfo` task that will show you jarId and config zip url is tied to currently configured vhVersion

supports limited configuration, everything is optional and has sensible defaults
```groovy
vhaddon {
    vhVersion = "latest" // all available versions can be fetched using the printAvailableVersions
    configDestinations = ["run"] // you can use multiple dirs (ex. for datagen)
    vhJarVersionPropName = "vault_hunters_version" // used by updateVHJarVersion to update gradle.properties
    zipUrl = null // if you want to fetch custom modpack, otherwise it fetches based on vhVersion
}
```
