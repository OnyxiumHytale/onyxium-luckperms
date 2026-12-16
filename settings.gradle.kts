rootProject.name = "onyxium-luckperms"

check(file("upstream/common/build.gradle").isFile) {
    "Fetch LuckPerms with git submodule update --init --recursive"
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("upstream/gradle/libs.versions.toml"))
        }
    }
}

include("api", "common", "common:loader-utils")
project(":api").projectDir = file("upstream/api")
project(":common").projectDir = file("upstream/common")
project(":common:loader-utils").projectDir = file("upstream/common/loader-utils")
