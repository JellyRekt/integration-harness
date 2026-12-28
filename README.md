# Integration Harness

Integration tests for Bukkit plugins against real Spigot servers in Docker.

The harness starts an actual Spigot server in a container with your plugin installed, drives it over
RCON, and lets the test read what the plugin wrote to disk. Nothing is mocked: the plugin is loaded
by Bukkit, and the commands a test sends are the commands an operator would type in the console.

One public type, `com.jellyrekt.integrationharness.TestServer`, is the whole API.

## Requirements

- **Docker**, installed and running. The harness shells out to `docker` for a preflight check and for
  building Spigot, and uses [Testcontainers](https://testcontainers.com/) to run the server.
- **Java 17 or newer** for the build that runs the tests. The harness itself is compiled to release 17.
  The server runs on Java 21 inside the container, which the harness builds for you.
- **Network access on the first run**, to download BuildTools and the plugins the artifact lock pins.

The first run for a Spigot version builds Spigot with
[BuildTools](https://www.spigotmc.org/wiki/buildtools/), in a container. That can take many minutes.
The result is cached, so later runs start in seconds.

## Adding the dependency

Snapshots are published to Maven Central's snapshot repository:

```xml
<repositories>
    <repository>
        <id>central-snapshots</id>
        <url>https://central.sonatype.com/repository/maven-snapshots/</url>
        <releases><enabled>false</enabled></releases>
        <snapshots><enabled>true</enabled></snapshots>
    </repository>
</repositories>

<dependency>
    <groupId>com.jellyrekt</groupId>
    <artifactId>integration-harness</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <scope>test</scope>
</dependency>
```

## Running integration tests behind a property

Integration tests cost minutes, so keep them out of the ordinary build. Name them `*IT`, run them with
failsafe, and skip them unless a property is set:

```xml
<properties>
    <harness.integration.skip>true</harness.integration.skip>
</properties>

<build>
    <plugins>
        <plugin>
            <artifactId>maven-failsafe-plugin</artifactId>
            <version>3.5.4</version>
            <configuration>
                <skipITs>${harness.integration.skip}</skipITs>
            </configuration>
            <executions>
                <execution>
                    <goals>
                        <goal>integration-test</goal>
                        <goal>verify</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>

<profiles>
    <profile>
        <id>spigot-integration</id>
        <activation>
            <property>
                <name>harness.integration.spigot</name>
                <value>true</value>
            </property>
        </activation>
        <properties>
            <harness.integration.skip>false</harness.integration.skip>
        </properties>
    </profile>
</profiles>
```

`mvn verify` then runs only the fast tests, and `mvn verify -Dharness.integration.spigot=true` runs the
integration tests too. The opt-in property is yours: the harness does not define one. This repository's
own `pom.xml` uses exactly the configuration above.

## The artifact lock

The harness reads `integration/spigot/artifacts-lock.json` from the **test classpath**, so the lock
belongs to the consumer, in `src/test/resources/integration/spigot/artifacts-lock.json`. The harness's
jar does not ship one; a missing lock fails naming that path.

```json
{
  "buildTools": {
    "version": "b203",
    "url": "https://github.com/SpigotMC/BuildTools/releases/download/build/b203/BuildTools.jar",
    "sha256": "6b3bf3238be93f5fbb34312cf3451e749247689aa1936d705c4531b5533e5a5f"
  },
  "spigot": {
    "version": "1.21.8",
    "buildToolsRevision": "1.21.8"
  },
  "plugins": [
    {
      "name": "VaultUnlocked",
      "version": "2.21.0",
      "url": "https://github.com/TheNewEconomy/VaultUnlocked/releases/download/2.21.0/VaultUnlocked-2.21.0.jar",
      "sha256": "4e9fcae67e4fc8253d8025fe82a31ae847b27fff680dcbb29c5af1f7ec9410d3"
    }
  ]
}
```

- `buildTools` — the BuildTools release that builds Spigot. It is *executed*, so it is pinned by bytes.
- `spigot.version` names the Spigot version the server runs; `spigot.buildToolsRevision` is the
  `--rev` BuildTools is given. The lock, not a system property, decides the version.
- `plugins[]` — third-party plugin binaries. Each is downloaded once, verified against its `sha256`, and
  cached. A cached file whose checksum no longer matches is deleted and fetched again.
- The parser rejects unknown fields, so a typo fails instead of being ignored.

Name a locked plugin in a test with `plugins("VaultUnlocked")`. A name that is not in the lock fails with
`Plugin is not pinned in the artifact lock: <name>`.

### Lock it, or let your build resolve it

This is the thing that is easy to get wrong, so it is worth stating plainly. There are two ways a jar
gets into the server, and which one an artifact wants depends on whether its version moves:

| | Artifact lock (`url` + `sha256`) | Your build, then `pluginJars(Path...)` |
|---|---|---|
| For | The pinned environment: BuildTools, Spigot, third-party plugin binaries | Artifacts whose version moves with your own development: your plugin's jar, co-developed snapshots |
| Pinned by | Bytes, a checksum | A Maven coordinate your `pom.xml` already tracks |
| Fetched by | The harness, over HTTP | Maven |

Prefer Maven for anything whose version moves with your development. Maven already owns snapshot
timestamp resolution, repository authentication, mirrors and offline mode; a `1.0.0-SNAPSHOT` has no
stable URL and no stable checksum, so it cannot be pinned by `url` + `sha256` at all.

Keep `url` + `sha256` for the environment. Those are bumped deliberately and rarely, so Maven's
advantages do not apply, and a checksum pins bytes rather than a coordinate. The test is not "is it on
Maven Central" — an environment input stays an environment input after someone publishes it.

The harness has no Maven client and never contacts a repository. It takes a `Path`. To hand it a Maven
artifact, let your build resolve the dependency and pass the path through. The
`maven-dependency-plugin`'s `properties` goal sets a property named `groupId:artifactId:type` to each
dependency's path in the local repository, and failsafe passes it on as a system property:

```xml
<dependency>
    <groupId>com.example</groupId>
    <artifactId>economy-plugin</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <scope>test</scope>
</dependency>
...
<plugin>
    <artifactId>maven-dependency-plugin</artifactId>
    <executions>
        <execution>
            <goals>
                <goal>properties</goal>
            </goals>
        </execution>
    </executions>
</plugin>
<plugin>
    <artifactId>maven-failsafe-plugin</artifactId>
    <configuration>
        <systemPropertyVariables>
            <economyPlugin.jar>${com.example:economy-plugin:jar}</economyPlugin.jar>
        </systemPropertyVariables>
    </configuration>
</plugin>
```

```java
TestServer.builder("economy-test")
        .pluginJars(
                Path.of("target/my-plugin.jar"),
                Path.of(System.getProperty("economyPlugin.jar")))
        .start();
```

## The public API

### Starting a server

```java
import com.jellyrekt.integrationharness.TestServer;

TestServer server = TestServer.builder("my-test")
        .pluginJar(Path.of("target/my-plugin.jar"))
        .plugins("VaultUnlocked")
        .knownPlayers("Alice", "Bob")
        .seedFile("MyPlugin/config.yml", "rate: 2\n")
        .copyFile(Path.of("target/my-extension.jar"), "MyPlugin/extensions/my-extension.jar")
        .start();
```

| Builder method | What it does |
|---|---|
| `TestServer.builder(String testId)` | Names the server's workspace directory. An existing workspace with that name is replaced. |
| `pluginJar(Path)` | The plugin under test, installed into `plugins/`. Shorthand for `pluginJars` with one jar. |
| `pluginJars(Path...)` | Every jar the test supplies: the plugin under test, test fixture plugins, jars resolved from Maven. |
| `plugins(String...)` | Other plugins, by their `plugins[].name` in the artifact lock. |
| `knownPlayers(String...)` | Players the server knows as having joined before, so commands resolve them by name. Each gets an offline-mode UUID, a `usercache.json` entry and saved player data. |
| `seedFile(String pathUnderPlugins, String content)` | Writes a text file under `plugins/` before the server starts, for example a plugin's `config.yml`. |
| `copyFile(Path source, String pathUnderPlugins)` | Copies a file unchanged under `plugins/`, for example a jar a plugin loads from its data folder. Call it once per file. |
| `dockerNetwork(String)` | Runs the server on a Docker network the test created, by name or id. |
| `start()` | Prepares the workspace, starts the server, and waits until it accepts commands. |

`seedFile` and `copyFile` take a path relative to `plugins/`, including the file name. An absolute path,
a path with a Windows root, or one that escapes `plugins/` is rejected with an `IllegalArgumentException`.

`start()` throws `IllegalStateException` when no plugin is set at all, a supplied jar is missing, a file
to copy is missing or is not a regular file, a named plugin is not in the lock, Docker is unavailable, or
the server does not come up within two minutes. The jar and file checks run before Docker is touched.

The server is started with `online-mode=false`, RCON enabled, a flat world, no structures and no mob
spawning, so it is as cheap and as deterministic as a real server gets.

### Driving the server

| Method | What it does |
|---|---|
| `String execute(String command)` | Runs a console command over RCON, without a leading slash, and returns its output. Throws `IllegalStateException` if RCON could not deliver it. |
| `boolean isPluginEnabled(String pluginName)` | Reads the `plugins` command's output. `false` if the plugin disabled itself during startup or was never loaded. |
| `String serverLog()` | The server's `logs/latest.log` so far — for example to assert *why* a plugin disabled itself. |
| `String networkAlias()` | The server's hostname on the network set with `dockerNetwork`. Throws if no network was set. |
| `Path pluginDataFolder(String pluginName)` | `plugins/<pluginName>` in the workspace, on the host. |
| `void stop()` | Stops the server gracefully (`stop` over RCON) and removes the container. The workspace stays. |
| `void deleteWorkspace()` | Deletes the workspace, unless runs are being kept. |

### Expecting a failed start

A plugin that rejects its configuration is a test case, not a build failure. The server still starts, so
assert on the plugin's state and the log:

```java
TestServer server = TestServer.builder("bad-config")
        .pluginJar(pluginJar)
        .seedFile("MyPlugin/config.yml", "rate: not-a-number\n")
        .start();
try {
    assertFalse(server.isPluginEnabled("MyPlugin"));
    assertTrue(server.serverLog().contains("rate must be a number"));
} finally {
    server.stop();
}
server.deleteWorkspace();
```

### Reading what the plugin wrote

Read files after `stop()`, so the plugin has flushed everything, and call `deleteWorkspace()` only once
the assertions have passed — a workspace that is never deleted is a workspace you can still inspect:

```java
TestServer server = TestServer.builder("balances")
        .pluginJar(pluginJar)
        .knownPlayers("Alice")
        .start();
try {
    server.execute("myplugin pay Alice 10");
} finally {
    server.stop();
}

Path balances = server.pluginDataFolder("MyPlugin").resolve("balances.yml");
assertTrue(Files.readString(balances).contains("Alice"));
server.deleteWorkspace();
```

### Sharing a Docker network

When a plugin needs another container — a database, a mock HTTP service — create the network in the
test, put both on it, and reach each by hostname. The server keeps publishing RCON to the host either
way, so `execute` is unaffected.

```java
try (Network network = Network.newNetwork();
        GenericContainer<?> database = new GenericContainer<>(DockerImageName.parse("mysql:8"))
                .withNetwork(network)
                .withNetworkAliases("database")) {
    database.start();

    TestServer server = TestServer.builder("mysql-backend")
            .pluginJar(pluginJar)
            .seedFile("MyPlugin/config.yml", "host: database\n")
            .dockerNetwork(network.getId())
            .start();
    try {
        // the plugin reaches the database at "database"; the database reaches
        // the server at server.networkAlias()
    } finally {
        server.stop();
    }
    server.deleteWorkspace();
}
```

The alias is generated per server (`spigot-<8 hex>`), so several servers on one network do not collide.
The harness never removes the network: the test owns it, and closing the `Network` does that.

### Several servers

There is no shared state between servers beyond the caches, so a test can start more than one — give
each its own `testId`, so each gets its own workspace and its own container. First-class support for
running them in parallel, and for the lifecycle that needs, is
[#6](https://github.com/JellyRekt/integration-harness/issues/6).

## Cache and run directories

**The cache** holds everything expensive and reusable: the BuildTools jar, the built Spigot jars
(`servers/spigot/<version>/buildtools-<build>/spigot.jar`), the downloaded plugin jars
(`plugins/<name>/<version>/`), and the runtime image's build context. It defaults to
`~/.jellyrekt/test-cache` and is safe to share between projects and to persist in CI.

**The run root** holds one workspace directory per `testId`: `server.jar`, `plugins/`, `logs/`,
`eula.txt`, `server.properties`, `usercache.json` and the world. It is bind-mounted into the container,
which is why `serverLog()` and `pluginDataFolder(...)` can read it from the host. It defaults to
`target/integration-runs`.

A workspace is deleted only by `deleteWorkspace()`, and only if runs are not being kept. Call it after
the assertions, never in a `finally`: then a failed run leaves its workspace — server log, world and all
— behind for you to look at. `start()` replaces an existing workspace with the same `testId`, so stale
ones do not accumulate per test.

### System properties

| Property | Environment variable | Default | Meaning |
|---|---|---|---|
| `jellyrekt.test.cache` | `JELLYREKT_TEST_CACHE` | `~/.jellyrekt/test-cache` | The cache root. |
| `harness.integration.runRoot` | | `target/integration-runs` | The run root. |
| `harness.integration.keepRuns` | | `false` | `true` keeps every workspace, even after `deleteWorkspace()`. |
| `harness.integration.docker.image` | | `jellyrekt-minecraft-test-runtime:latest` | The image the server and BuildTools run in. |
| `harness.integration.buildTools.timeout` | | `PT30M` | How long BuildTools may take, as an ISO-8601 duration. |

The system property wins over the environment variable. Pass them through failsafe's
`systemPropertyVariables`, as with the Maven artifact path above.

## Not here yet

These are tracked for 1.0 and are not in the API today, so do not plan a test around them:

- [#3](https://github.com/JellyRekt/integration-harness/issues/3) and
  [#9](https://github.com/JellyRekt/integration-harness/issues/9) — running a test against several
  Spigot and Paper versions. Today the lock names one version.
- [#5](https://github.com/JellyRekt/integration-harness/issues/5) — restarting a server against the same
  state, to test what a plugin persists.
- [#6](https://github.com/JellyRekt/integration-harness/issues/6) — running several servers at once.
- [#7](https://github.com/JellyRekt/integration-harness/issues/7) — bot players, for tests that need a
  player actually online rather than a console command.

## Building this repository

```
mvn verify                                      # unit tests only
mvn verify -Dharness.integration.spigot=true    # and SpigotServerIT
```

The integration tests start Docker containers that bind-mount paths from the *host's* filesystem, so
running them inside a build container takes some care. What works:

- A Maven image with the Docker CLI added, and the host's Docker socket mounted.
- `TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal`, so the test reaches the published RCON port.
- The repository and the test cache mounted at their Docker Desktop host paths
  (`/run/desktop/mnt/host/c/...`), with `-Djellyrekt.test.cache` pointing at the mounted cache, because
  the paths the harness bind-mounts are resolved by the host's daemon, not inside the build container.

## Licence

MIT. See [LICENSE](LICENSE).
