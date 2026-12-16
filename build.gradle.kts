import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.credentials.PasswordCredentials
import org.gradle.authentication.http.BasicAuthentication

plugins {
    java
    `maven-publish`
    id("com.gradleup.shadow") version "9.6.1" apply false
}

group = "dev.onyxium"

allprojects {
    repositories {
        mavenCentral()
        maven("https://repo.onyxium.dev/snapshots") {
            content { includeGroup("dev.onyxium") }
        }
        maven("https://repo.lucko.me/") {
            content { includeGroup("me.lucko.configurate") }
        }
    }
    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }
}

subprojects {
    apply(plugin = "java")
    group = "me.lucko.luckperms"
    version = providers.gradleProperty("luckPermsVersion").get()
    extra["fullVersion"] = version
    layout.buildDirectory = rootProject.layout.buildDirectory.dir("upstream/$name")
}

java.toolchain.languageVersion.set(JavaLanguageVersion.of(25))

val adapter = sourceSets.create("adapter")
val onyxium = "dev.onyxium:onyxium-api:${providers.gradleProperty("onyxiumVersion").get()}"
val loader = configurations.create("loader") { isTransitive = false }

dependencies {
    compileOnly(onyxium)
    compileOnly(project(":api"))
    compileOnly(project(":common:loader-utils"))
    loader(project(":api"))
    loader(project(":common:loader-utils"))

    add(adapter.compileOnlyConfigurationName, onyxium)
    add(adapter.compileOnlyConfigurationName, sourceSets.main.get().output)
    add(adapter.compileOnlyConfigurationName, project(":common:loader-utils"))
    add(adapter.compileOnlyConfigurationName, project(":common"))
    add(adapter.runtimeOnlyConfigurationName, project(":common")) { isTransitive = false }
    add(adapter.implementationConfigurationName, "com.google.guava:guava:19.0")
    add(adapter.implementationConfigurationName, "com.google.code.gson:gson:2.7")
}

tasks.named<JavaCompile>(adapter.compileJavaTaskName) {
    options.compilerArgs.add("-parameters")
}

val engine = tasks.register<ShadowJar>("engine") {
    destinationDirectory.set(layout.buildDirectory.dir("engine"))
    archiveFileName.set("luckperms-onyxium.jarinjar")
    from(adapter.output)
    configurations.set(listOf(project.configurations[adapter.runtimeClasspathConfigurationName]))

    // LuckPerms downloads these libraries into its own namespace at runtime.
    relocate("com.google.common", "me.lucko.luckperms.lib.guava")
    relocate("com.google.gson", "me.lucko.luckperms.lib.gson")
    relocate("net.kyori.adventure", "me.lucko.luckperms.lib.adventure")
    relocate("net.kyori.event", "me.lucko.luckperms.lib.eventbus")
    relocate("com.github.benmanes.caffeine", "me.lucko.luckperms.lib.caffeine")
    relocate("okio", "me.lucko.luckperms.lib.okio")
    relocate("okhttp3", "me.lucko.luckperms.lib.okhttp3")
    relocate("net.bytebuddy", "me.lucko.luckperms.lib.bytebuddy")
    relocate("me.lucko.commodore", "me.lucko.luckperms.lib.commodore")
    relocate("org.mariadb.jdbc", "me.lucko.luckperms.lib.mariadb")
    relocate("com.mysql", "me.lucko.luckperms.lib.mysql")
    relocate("org.postgresql", "me.lucko.luckperms.lib.postgresql")
    relocate("com.zaxxer.hikari", "me.lucko.luckperms.lib.hikari")
    relocate("com.mongodb", "me.lucko.luckperms.lib.mongodb")
    relocate("org.bson", "me.lucko.luckperms.lib.bson")
    relocate("redis.clients.jedis", "me.lucko.luckperms.lib.jedis")
    relocate("io.nats.client", "me.lucko.luckperms.lib.nats")
    relocate("com.rabbitmq", "me.lucko.luckperms.lib.rabbitmq")
    relocate("org.apache.commons.pool2", "me.lucko.luckperms.lib.commonspool2")
    relocate("ninja.leaping.configurate", "me.lucko.luckperms.lib.configurate")
    relocate("org.yaml.snakeyaml", "me.lucko.luckperms.lib.yaml")
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("onyxium.json") {
        expand(mapOf("version" to project.version))
    }
}

tasks.jar {
    dependsOn(loader)
    from({ loader.map { zipTree(it) } }) { exclude("META-INF/MANIFEST.MF") }
    from(engine)
    from("upstream/LICENSE.txt") { rename { "LICENSE-LuckPerms.txt" } }
    from("LICENSE")
}

val repository = if (version.toString().endsWith("-SNAPSHOT")) "snapshots" else "releases"
val projectUrl = "https://github.com/OnyxiumHytale/onyxium-luckperms"

publishing {
    publications.register<MavenPublication>("maven") {
        from(components["java"])
        pom {
            name.set("LuckPerms for Onyxium")
            description.set("LuckPerms permission provider for the Onyxium proxy")
            url.set(projectUrl)
            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/license/mit")
                }
            }
            developers {
                developer {
                    id.set("oskarscot")
                    url.set("https://github.com/oskarscot")
                    roles.add("Onyxium adapter author")
                }
                developer {
                    id.set("lucko")
                    url.set("https://github.com/lucko")
                    roles.add("LuckPerms author")
                }
            }
            scm {
                url.set(projectUrl)
                connection.set("scm:git:$projectUrl.git")
                developerConnection.set("scm:git:ssh://git@github.com/OnyxiumHytale/onyxium-luckperms.git")
            }
        }
    }

    repositories.maven {
        name = "reposilite"
        url = uri("https://repo.onyxium.dev/$repository")
        credentials(PasswordCredentials::class)
        authentication {
            create<BasicAuthentication>("basic")
        }
    }
}
