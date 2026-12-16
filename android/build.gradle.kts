buildscript {
    repositories {
        if (System.getenv("PINGY_CORE_ONLY") == null) google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.20")
        classpath("org.jetbrains.kotlin:kotlin-serialization:2.1.20")
        if (System.getenv("PINGY_CORE_ONLY") == null) {
            classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.20")
            classpath("com.android.tools.build:gradle:8.9.1")
        }
    }
}
