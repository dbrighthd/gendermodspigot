# Paper Plugin for Wildfire's Female Gender Mod

Download from Modrinth: https://modrinth.com/plugin/female-gender-spigot

This plugin allows players using [Wildfire's Female Gender Mod](https://modrinth.com/mod/female-gender) to sync when
playing on a Paper 1.21.8+ server. Spigot does not expose the configuration-phase connection API required by protocol 6.
This was made by me as a member of the community and is NOT affiliated with the Wildfire's
Female Gender Mod.

Wildfire's Female Gender Mod is still required on the client to access its features, all this does is sync
player-specific settings as it would on a Fabric server with the mod installed.

It *should* support both Fabric and Forge players.

Thank you to [Flamgop](https://github.com/Flamgop) for the help with learning how to make a plugin, and others for
keeping this up to date!

Acknowledged Contributors:

- [Stigstille](https://github.com/Stigstille)
- [winnpixie](https://github.com/winnpixie)
- [BF-GO](https://github.com/BF-GO)
- [LunarKittyy](https://github.com/LunarKittyy)

## Build Instructions

1. (Optional) Open the project in your IDE of choice (i.e. Eclipse, IntelliJ IDEA, NetBeans, etc.)
2. Compile and run the tests with `mvn clean verify`.
3. Copy the JAR file from the `target` folder to your server's `plugins` directory.
4. Enjoy synced gender settings!

## Configuration Help

### Mod

`protocol` (Which packet format to use)

| Protocol |             Mod             |
|:--------:|:---------------------------:|
|    2     |        2.8.1 - 3.0.1        |
|    3     |        3.1.0 - 4.0.0        |
|    4     |        4.0.1 - 4.3.4        |
|    5     | 5.0.0-beta.2 - 5.0.0-beta.4 |
|    6     |        5.0.0-beta.5+        |

Setting this value to -1 will try using the newest known protocol, so you won't need to change it manually
each time you update the mod and plugin.