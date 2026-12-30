# Optional business notices

Sell Box 2.2.1 preserves existing Minecraft system chat and actionbar
delivery. It adds an invisible Bubble Anyway v1 presentation marker to:

- successful physical and virtual Sell Box sales;
- successful deferred-currency synchronization on login;
- stale quote warnings and non-owner open rejections.

These are still native server messages sent only to the original recipient;
no Bubble channel, dependency, global interception, server capability or
business-specific UI Library adapter is added. Sale settlement, permissions,
translation keys, formatting, currency events, preferences and sounds remain
unchanged. The virtual sale emits both native channels as before; each
physical/deferred sale follows the original notification checkboxes.

The common Minecraft adapter in `common/src/minecraft/java` creates an
unstyled empty root, then attaches an empty sibling with a Style insertion
value `bubbleanyway.notice.v1/qshop_sellbox/<uuid>`, followed by the exact
original component. If both native channels are enabled, the same marked
component is delivered twice with one event ID. Independent logical events
have distinct UUIDs. Unsupported, absent or disabled Bubble receivers can
display the normal unchanged text; interactive or oversized content must
remain native if not accepted by the receiver.

Native common Java remains separate from the loader-neutral business logic.
Each target uses its existing platform mappings/source generation and native
system message APIs; no change to target loader versions or QShop requirements.

Run the real Minecraft component structural checks for any Gradle target
with its existing target-specific dependency arguments:

    gradlew businessNoticeChecks -Pqshop_jar=<matching-core-jar>

This checks root style, marker source and UUID, original object/style,
fallback text and independent event IDs. It is not a network, UI, or
transaction settlement test. Those require an isolated server and client.
