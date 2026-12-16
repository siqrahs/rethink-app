rootProject.name = "rethink"
include(":app")
include(":benchmark")
include(":tor-module")

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("gradle/lib.toml"))
        }
    }

    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)

    repositories {
        google()
        mavenCentral()
        // Guardian Project Maven Repository (hosts tor-android AAR)
        maven {
            name = "GuardianProject"
            url = uri("https://raw.githubusercontent.com/guardianproject/gpmaven/master")
        }

        // firestack AAR is not on google()/mavenCentral(); it must be fetched
        // from the repository selected via `firestackRepo` in gradle.properties.
        // NOTE: with RepositoriesMode.PREFER_SETTINGS, repositories declared in
        // project build.gradle files are ignored
        val firestackRepo = providers.gradleProperty("firestackRepo").orElse("github").get()

        if (firestackRepo == "jitpack") {
            // jitpack.io/#celzero/firestack
            maven { url = uri("https://jitpack.io") }
        } else if (firestackRepo == "github") {
            // maven.pkg.github.com/celzero/firestack
            maven {
                name = "GitHubPackages"
                url = uri("https://maven.pkg.github.com/celzero/firestack")
                credentials {
                    username = providers.gradleProperty("gpr.user").orElse(providers.environmentVariable("USERNAME_GITHUB")).getOrNull()
                    password = providers.gradleProperty("gpr.key").orElse(providers.environmentVariable("TOKEN_GITHUB")).getOrNull()
                }
            }
        }
        // "ossrh": no-op; mavenCentral (com.celzero:firestack) is already included
    }
}
