# LuckPerms for Onyxium

Manage proxy permissions with [LuckPerms](https://luckperms.net/). The adapter runs LuckPerms inside [Onyxium](https://github.com/OnyxiumHytale/onyxium) and supplies permissions to the proxy and its plugins.

## Install

Use Java 25 and Onyxium `0.1.2-SNAPSHOT`. Download the plugin JAR from [GitHub Releases](https://github.com/OnyxiumHytale/onyxium-luckperms/releases) or pick a [development build](https://repo.onyxium.dev/#/snapshots/dev/onyxium/onyxium-luckperms/0.1.0-SNAPSHOT).

1. Stop the proxy. Move `onyxium-permissions.jar` or any other permission provider out of the proxy’s `plugins/` folder. Keep its data in case you want to switch back. Existing grants aren’t imported.
2. Copy the downloaded JAR into that folder.
3. Start the proxy and run `lpo info` in its console.

LuckPerms downloads its libraries on first use. It stores its configuration and local H2 database in `plugins/luckperms/`. You can change the [storage settings](https://luckperms.net/wiki/Storage-types) in `config.yml`.

## Give players access

Have the player sign in once so LuckPerms knows their name and UUID. To let Alex switch servers, run these commands in the proxy console.

```text
lpo user Alex permission set onyxium.server true
lpo user Alex permission check onyxium.server
```

Use `lpo` in the console or `/lpo` in game. The long form is `luckpermsonyxium`. This leaves `/lp` available to the Hytale server. Players need the usual [LuckPerms command permissions](https://luckperms.net/wiki/Command-Usage).

### Limit a permission to one backend

```text
lpo creategroup builders
lpo group builders permission set example.build true backend=survival
lpo user Alex parent add builders
```

Alex now has the example permission while connected to Survival. The `backend` context follows the player’s current backend, so it’s absent during initial login. The `server` context identifies the proxy and defaults to `proxy`.

This plugin handles proxy permissions. For permissions inside a Hytale server, install LuckPerms for Hytale there too. You can point both installations at a shared database.

## Plugin integration

Onyxium plugins can call `player.hasPermission("example.build")` without depending on LuckPerms. For direct API access, declare `"dependencies": ["luckperms"]` in `onyxium.json`, use `compileOnly("net.luckperms:api:5.5")` and look up the service during `enable()`.

```java
var luckPerms = proxyServer().services().get(LuckPerms.class).orElseThrow();
```

The outer JAR contains the API and plugin entry point. The adapter under `src/adapter/` runs with the LuckPerms engine in an isolated class loader. The build uses the API, shared engine and loader utilities from [LuckPerms 5.5.96](https://github.com/LuckPerms/LuckPerms/tree/6505d454bc5fa2c5114a075c5be283bb5f2d183e). The upstream MIT licence is included in the plugin JAR.

## Build and publish

To build the plugin from source, include the pinned LuckPerms submodule.

```sh
git clone --recurse-submodules git@github.com:OnyxiumHytale/onyxium-luckperms.git
cd onyxium-luckperms
./gradlew :jar
```

If you already cloned the repository, run `git submodule update --init --recursive` first.

The plugin JAR is in `build/libs/`. Run `./gradlew build` to include the upstream tests or `./gradlew :publishToMavenLocal` to check the Maven publication locally.

[GitHub Actions](https://github.com/OnyxiumHytale/onyxium-luckperms/actions/workflows/build.yml) offers the JAR as a download on each successful build. Pushes to `main` also publish `dev.onyxium:onyxium-luckperms:0.1.0-SNAPSHOT` to [Onyxium snapshots](https://repo.onyxium.dev/snapshots). A tag such as `v0.1.0` publishes version `0.1.0` to [Onyxium releases](https://repo.onyxium.dev/releases) and attaches the JAR to the GitHub release.

## Credits

[lucko](https://github.com/lucko) created [LuckPerms](https://github.com/LuckPerms/LuckPerms). Thanks to lucko and everyone who contributes to the project. [oskarscot](https://github.com/oskarscot) wrote the Onyxium adapter.
