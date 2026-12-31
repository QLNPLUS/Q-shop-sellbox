import java.util.Properties
plugins { java }
val routing = Properties().apply { rootDir.resolve("market-routing.properties").reader(Charsets.UTF_8).use { load(it) } }
val profile = routing.getProperty("target." + project.name) ?: error("Missing market profile " + project.name)
val marketEnabled = routing.getProperty("profile." + profile)?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: error("Missing market flags")
val marketFlags = routing.getProperty("flags").split(',')
require(marketEnabled.all { it in marketFlags })
stonecutter {
    constants { marketFlags.forEach { flag -> put(flag, flag in marketEnabled) } }

}
tasks.register<Sync>("exportSellBoxMarketSources") {
    from(sourceSets.main.get().java)
    include("com/qshop/sellbox/MarketFence.java","com/qshop/sellbox/NbtStrings.java")
    into(layout.buildDirectory.dir("sellbox-market-export"))
}

// A read-only plan and an explicit, optional native check/build per Stonecutter node.
apply(from = rootDir.resolve("native-entry.gradle.kts"))
