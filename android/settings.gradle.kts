/* Pingy Sport: app Wear OS + app telefono + logica comune.
   PINGY_CORE_ONLY=1 costruisce solo il modulo core (Kotlin puro), utile dove
   l'Android SDK non è disponibile: i test della logica girano ovunque. */
val coreOnly = System.getenv("PINGY_CORE_ONLY") != null

pluginManagement {
    repositories {
        if (System.getenv("PINGY_CORE_ONLY") == null) google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (System.getenv("PINGY_CORE_ONLY") == null) google()
        mavenCentral()
    }
}

rootProject.name = "PingySport"
include(":core")
if (!coreOnly) include(":wear", ":mobile")
