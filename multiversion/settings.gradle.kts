pluginManagement { repositories { gradlePluginPortal(); mavenCentral(); maven("https://maven.kikugie.dev/releases") } }
plugins { id("dev.kikugie.stonecutter") version "0.10.2" }
rootProject.name = "sellbox-multiversion"
val routing = java.util.Properties().apply {
    rootDir.resolve("market-routing.properties").reader(Charsets.UTF_8).use { load(it) }
}
stonecutter { create(rootProject) {
    val native = rootDir.parentFile.resolve("platforms").listFiles().orEmpty().filter {
        it.resolve("gradle.properties").isFile && it.resolve("gradlew.bat").isFile &&
            it.name.substringBefore('-') in setOf("fabric","forge","neoforge")
    }.sortedBy { it.name }
    require(native.size == 24 && native.map { "target."+it.name }.toSet() == routing.stringPropertyNames().filter { it.startsWith("target.") }.toSet())
    native.forEach { dir ->
        val props = java.util.Properties()
        dir.resolve("gradle.properties").reader(Charsets.UTF_8).use { props.load(it) }
        val script = dir.resolve("build.gradle").readText()
        val actual = if (dir.name.startsWith("forge-"))
            Regex("net\\.minecraftforge:forge:([0-9.]+)-[0-9.]+").find(script)!!.groupValues[1]
        else props.getProperty("minecraft_version") ?: Regex("archivesName\\s*=.*?-neoforge-([0-9.]+)").find(script)!!.groupValues[1]
        require(actual == dir.name.substringAfter("-"))
        version(dir.name, actual)
    }
    vcsVersion = "fabric-1.20.1"
} }
