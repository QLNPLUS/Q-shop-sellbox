# QShop Sell Box on Fabric 26.1.2

Install the independent Sell Box JAR alongside the matching Minecraft 26.1.2
Fabric QShop (2.3.x) and Fabric API 0.155.3+26.1.2, with Fabric Loader 0.20.1
or newer and Java 25. Jade 26.1.2+fabric is optional.

From this module, use its standalone Gradle wrapper and the native non-remapped
QShop 26.1.2 JAR for compilation:

```text
gradlew build check jar -Pqshop_jar=/absolute/path/to/qshop-fabric-26.1.2-2.3.2.jar
```

On Windows use `gradlew.bat` and a Java 25 JDK. For an offline build,
`-Pjade_jar=<official Jade 26.1.2+fabric JAR>` accepts only the pinned
SHA-512. Install the plain JAR in build/libs, not a different loader's JAR
or a remapped JAR from an older Minecraft target.

The native Fabric hopper and menu share one persisted inventory. Sales use
QShop's server-side UUID wallet, including for offline owners. The item
stock is removed only after full credit is confirmed. The `/sellbox`
command still uses a slot-only screen. The settings and Jade displays use
the same tick cadence as the other targets.

This target does not include a KubeJS bridge or a cross-version/cross-loader
world migration utility.

For optional per-item pricing, see [Fabric 26.x markets](../native-26x/fabric/README.md).
