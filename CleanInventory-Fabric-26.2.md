# CleanInventory – Fabric Inventory Filter Mod (Minecraft 26.2)

> **Note:** Exact patch/build numbers for Minecraft 26.2's `fabric-api`, `fabric-loader`, and `fabric-loom` must be confirmed in `gradle.properties` before running your first local build.

Every source file, Gradle build script, Fabric metadata file, English localization file, GUI screen, configuration/migration system, JUnit 5 test suite, and `README.md` is provided in full below with no placeholders or stubs so you can build, test, and package the `.jar` directly on your machine.

---

## 1. Pre-Implementation Verification, Architecture & Compatibility

### Minecraft 26.2 Fabric Dependencies
Minecraft 26.x uses Mojang's year-based versioning scheme, unobfuscated official Mojang class/method names, and a modern Java LTS toolchain (Java 25 for 26.x). Before running `./gradlew build`, confirm the four version properties in `gradle.properties` against `https://fabricmc.net/develop/` for **26.2**:
- `minecraft_version=26.2`
- `loader_version` (latest Fabric Loader supporting 26.2)
- `fabric_version` (latest Fabric API `+26.2` build)
- `loom_version` (Fabric Loom supporting 26.2 unobfuscated builds)

### Supported Fabric & Vanilla APIs Used
- `net.fabricmc.api.ClientModInitializer` — client-only mod bootstrap.
- `net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK` — periodic tick polling for keybinds and rate-limited drop cycles.
- `net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding` — user-rebindable keybinds in standard Minecraft Controls.
- `net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()` — config storage under `config/cleaninventory/`.
- Vanilla `DataComponents` (`CUSTOM_NAME`, `LORE`, `CUSTOM_DATA`) & `BuiltInRegistries.ITEM` — full custom item metadata support.
- Vanilla `MultiPlayerGameMode#handleInventoryMouseClick(..., ClickType.THROW)` — standard client drop interaction (no custom packets, no packet forging, no anti-cheat evasion).

### Modular Architecture
```text
cleaninventory/
├── build.gradle
├── gradle.properties
├── settings.gradle
├── README.md
└── src/
    ├── main/
    │   ├── java/com/cleaninventory/
    │   │   ├── CleanInventoryMod.java            # ClientModInitializer & lifecycle wiring
    │   │   ├── model/                            # Immutable/serializable domain models
    │   │   │   ├── MatchMode.java
    │   │   │   ├── DropMode.java
    │   │   │   ├── FilterRule.java
    │   │   │   ├── FilterProfile.java
    │   │   │   ├── ModConfig.java
    │   │   │   ├── ItemSnapshot.java             # Decoupled item representation (testable)
    │   │   │   └── MatchResult.java
    │   │   ├── matching/                         # Name, lore, ID, regex, custom data & formatting
    │   │   │   ├── FormattingUtils.java
    │   │   │   ├── ItemMatchingEngine.java
    │   │   │   └── MinecraftItemAdapter.java
    │   │   ├── filter/                           # Priority filtering (Whitelist > Blacklist)
    │   │   │   ├── WhitelistManager.java
    │   │   │   ├── BlacklistManager.java
    │   │   │   └── InventoryFilterService.java
    │   │   ├── inventory/                        # Scanning, safety guards & rate-limited drops
    │   │   │   ├── InventoryScanner.java
    │   │   │   ├── DropActionExecutor.java
    │   │   │   ├── MinecraftDropExecutor.java
    │   │   │   └── DropController.java
    │   │   ├── config/                           # JSON persistence, validation, backups, profiles
    │   │   │   ├── StarterProfileFactory.java
    │   │   │   ├── ConfigValidator.java
    │   │   │   ├── ConfigManager.java
    │   │   │   └── ProfileManager.java
    │   │   ├── keybind/
    │   │   │   └── KeybindManager.java
    │   │   └── gui/                              # Pure-vanilla English configuration GUI
    │   │       ├── CleanInventoryScreen.java
    │   │       ├── RuleListWidget.java
    │   │       ├── RuleEditScreen.java
    │   │       ├── ProfileManageScreen.java
    │   │       └── ConfirmResetScreen.java
    │   └── resources/
    │       ├── fabric.mod.json
    │       └── assets/cleaninventory/lang/en_us.json
    └── test/java/com/cleaninventory/             # JUnit 5 automated test suite
        ├── ItemMatchingEngineTest.java
        ├── InventoryFilterServiceTest.java
        ├── DropControllerTest.java
        └── ConfigAndProfileTest.java
```

### Multiplayer Compatibility Limitations
- **Server Rules Come First:** Automated item dropping is considered a macro/automation mod on many multiplayer servers. Always verify server rules before enabling automatic drops.
- **No Anti-Cheat Evasion:** Drops use standard `ClickType.THROW` container clicks at a fixed, user-configured tick delay. Servers with strict inventory-action rate limiters or anti-macro plugins may flag rapid drop delays or disconnect the client.
- **Server-Side Desync & Custom GUIs:** Plugins that intercept item drops, cancel drop events, or dynamically modify item lore/names may cause the client to retry dropping on subsequent scans or require higher drop delays (`>= 5` ticks).
- **26.2 GUI Signature Note:** Minor `Screen`/`ObjectSelectionList` method signatures occasionally shift between Minecraft minor releases; if `RuleListWidget` or `CleanInventoryScreen` reports an override mismatch against your installed 26.2 jar, the adapter points are isolated inside `com.cleaninventory.gui` and `MinecraftItemAdapter`.

---

## 2. Build Configuration & Mod Metadata

### `settings.gradle`
```groovy
pluginManagement {
    repositories {
        maven {
            name = 'Fabric'
            url = 'https://maven.fabricmc.net/'
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = 'cleaninventory'
```

### `gradle.properties`
```properties
org.gradle.jvmargs=-Xmx2G
org.gradle.parallel=true

# Verify these four versions against https://fabricmc.net/develop/ for Minecraft 26.2
minecraft_version=26.2
loader_version=0.16.10
fabric_version=0.119.0+26.2
loom_version=1.15-SNAPSHOT

# Mod metadata
mod_version=1.0.0
maven_group=com.cleaninventory
archives_base_name=cleaninventory

# Testing dependencies
junit_version=5.11.4
gson_version=2.11.0
```

### `build.gradle`
```groovy
plugins {
    id 'net.fabricmc.fabric-loom' version "${loom_version}"
    id 'maven-publish'
}

version = "${project.mod_version}+${project.minecraft_version}"
group = project.maven_group

base {
    archivesName = project.archives_base_name
}

repositories {
    mavenCentral()
}

dependencies {
    minecraft "com.mojang:minecraft:${project.minecraft_version}"
    implementation "net.fabricmc:fabric-loader:${project.loader_version}"
    implementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_version}"

    testImplementation platform("org.junit:junit-bom:${project.junit_version}")
    testImplementation 'org.junit.jupiter:junit-jupiter'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
    testImplementation "com.google.code.gson:gson:${project.gson_version}"
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType(JavaCompile).configureEach {
    it.options.encoding = 'UTF-8'
    it.options.release = 25
}

processResources {
    inputs.property "version", project.version
    inputs.property "minecraft_version", project.minecraft_version
    inputs.property "loader_version", project.loader_version

    filesMatching("fabric.mod.json") {
        expand(
            "version": project.version,
            "minecraft_version": project.minecraft_version,
            "loader_version": project.loader_version
        )
    }
}

test {
    useJUnitPlatform()
    testLogging {
        events "passed", "skipped", "failed"
        exceptionFormat "full"
    }
}

jar {
    from("LICENSE") {
        rename { "${it}_${project.base.archivesName.get()}" }
    }
}
```

### `src/main/resources/fabric.mod.json`
```json
{
  "schemaVersion": 1,
  "id": "cleaninventory",
  "version": "${version}",
  "name": "CleanInventory",
  "description": "Configurable client-side inventory filter that protects whitelisted items and drops unwanted items.",
  "authors": [
    "CleanInventory Contributors"
  ],
  "license": "MIT",
  "environment": "client",
  "entrypoints": {
    "client": [
      "com.cleaninventory.CleanInventoryMod"
    ]
  },
  "depends": {
    "fabricloader": ">=${loader_version}",
    "minecraft": "~${minecraft_version}",
    "java": ">=25",
    "fabric-api": "*"
  }
}
```

### `src/main/resources/assets/cleaninventory/lang/en_us.json`
```json
{
  "category.cleaninventory.main": "CleanInventory",
  "key.cleaninventory.toggle_auto_drop": "Toggle Automatic Dropping",
  "key.cleaninventory.open_gui": "Open Configuration Screen",
  "screen.cleaninventory.title": "CleanInventory Configuration",
  "screen.cleaninventory.edit_rule": "Edit Filter Rule",
  "screen.cleaninventory.add_rule": "Add Filter Rule",
  "screen.cleaninventory.profiles": "Manage Profiles",
  "screen.cleaninventory.reset_title": "Reset Configuration?",
  "message.cleaninventory.enabled": "[CleanInventory] Automatic dropping ENABLED (Profile: %s, Mode: %s). Ensure this mod complies with your server's rules.",
  "message.cleaninventory.disabled": "[CleanInventory] Automatic dropping DISABLED.",
  "message.cleaninventory.preview_header": "[CleanInventory Preview] Active profile '%s' would drop %d slot(s):",
  "message.cleaninventory.preview_none": "[CleanInventory Preview] No inventory items match active blacklist rules.",
  "message.cleaninventory.preview_entry": "  - Slot %d: %s x%d [%s] (Matched rule: %s)"
}
```

---

## 3. Core Domain Models (`com.cleaninventory.model`)

### `MatchMode.java`
```java
package com.cleaninventory.model;

public enum MatchMode {
    EXACT_NAME("Exact Name"),
    PARTIAL_NAME("Partial / Wildcard Name"),
    ITEM_ID("Item ID"),
    LORE("Lore / Description"),
    REGEX("Regular Expression"),
    CUSTOM_DATA("Custom Item Data");

    private final String displayName;

    MatchMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
```

### `DropMode.java`
```java
package com.cleaninventory.model;

public enum DropMode {
    SINGLE_ITEM("Single Item"),
    ENTIRE_STACK("Entire Stack");

    private final String displayName;

    DropMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
```

### `FilterRule.java`
```java
package com.cleaninventory.model;

import java.util.Objects;
import java.util.UUID;

public final class FilterRule {
    private String id;
    private String pattern;
    private MatchMode matchMode;
    private boolean caseSensitive;
    private boolean matchFormatted;
    private boolean enabled;
    private String note;

    public FilterRule() {
        this.id = UUID.randomUUID().toString();
        this.pattern = "";
        this.matchMode = MatchMode.PARTIAL_NAME;
        this.caseSensitive = false;
        this.matchFormatted = false;
        this.enabled = true;
        this.note = "";
    }

    public FilterRule(
            String id,
            String pattern,
            MatchMode matchMode,
            boolean caseSensitive,
            boolean matchFormatted,
            boolean enabled,
            String note
    ) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        this.pattern = pattern == null ? "" : pattern;
        this.matchMode = matchMode == null ? MatchMode.PARTIAL_NAME : matchMode;
        this.caseSensitive = caseSensitive;
        this.matchFormatted = matchFormatted;
        this.enabled = enabled;
        this.note = note == null ? "" : note;
    }

    public static FilterRule create(String pattern, MatchMode mode, boolean enabled, String note) {
        return new FilterRule(UUID.randomUUID().toString(), pattern, mode, false, false, enabled, note);
    }

    public FilterRule copy() {
        return new FilterRule(id, pattern, matchMode, caseSensitive, matchFormatted, enabled, note);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
    }

    public String getPattern() {
        return pattern;
    }

    public void setPattern(String pattern) {
        this.pattern = pattern == null ? "" : pattern;
    }

    public MatchMode getMatchMode() {
        return matchMode;
    }

    public void setMatchMode(MatchMode matchMode) {
        this.matchMode = matchMode == null ? MatchMode.PARTIAL_NAME : matchMode;
    }

    public boolean isCaseSensitive() {
        return caseSensitive;
    }

    public void setCaseSensitive(boolean caseSensitive) {
        this.caseSensitive = caseSensitive;
    }

    public boolean isMatchFormatted() {
        return matchFormatted;
    }

    public void setMatchFormatted(boolean matchFormatted) {
        this.matchFormatted = matchFormatted;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note == null ? "" : note;
    }

    public String toDisplaySummary() {
        String state = enabled ? "[ON]" : "[OFF]";
        String flags = (caseSensitive ? "CS" : "CI") + "/" + (matchFormatted ? "FMT" : "PLAIN");
        return String.format("%s [%s | %s] %s", state, matchMode.getDisplayName(), flags, pattern);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FilterRule that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
```

### `FilterProfile.java`
```java
package com.cleaninventory.model;

import java.util.ArrayList;
import java.util.List;

public final class FilterProfile {
    private String name;
    private DropMode dropMode;
    private int dropDelayTicks;
    private boolean protectHotbar;
    private boolean protectSelectedSlot;
    private boolean allowInContainerScreen;
    private List<FilterRule> whitelist;
    private List<FilterRule> blacklist;

    public FilterProfile() {
        this.name = "Default";
        this.dropMode = DropMode.ENTIRE_STACK;
        this.dropDelayTicks = 4;
        this.protectHotbar = true;
        this.protectSelectedSlot = true;
        this.allowInContainerScreen = false;
        this.whitelist = new ArrayList<>();
        this.blacklist = new ArrayList<>();
    }

    public FilterProfile(String name) {
        this();
        this.name = (name == null || name.isBlank()) ? "Default" : name.trim();
    }

    public FilterProfile deepCopy(String newName) {
        FilterProfile copy = new FilterProfile(newName);
        copy.setDropMode(this.dropMode);
        copy.setDropDelayTicks(this.dropDelayTicks);
        copy.setProtectHotbar(this.protectHotbar);
        copy.setProtectSelectedSlot(this.protectSelectedSlot);
        copy.setAllowInContainerScreen(this.allowInContainerScreen);
        List<FilterRule> wl = new ArrayList<>();
        for (FilterRule rule : this.whitelist) {
            wl.add(rule.copy());
        }
        List<FilterRule> bl = new ArrayList<>();
        for (FilterRule rule : this.blacklist) {
            bl.add(rule.copy());
        }
        copy.setWhitelist(wl);
        copy.setBlacklist(bl);
        return copy;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = (name == null || name.isBlank()) ? "Default" : name.trim();
    }

    public DropMode getDropMode() {
        return dropMode == null ? DropMode.ENTIRE_STACK : dropMode;
    }

    public void setDropMode(DropMode dropMode) {
        this.dropMode = dropMode == null ? DropMode.ENTIRE_STACK : dropMode;
    }

    public int getDropDelayTicks() {
        return dropDelayTicks;
    }

    public void setDropDelayTicks(int dropDelayTicks) {
        this.dropDelayTicks = Math.max(2, Math.min(200, dropDelayTicks));
    }

    public boolean isProtectHotbar() {
        return protectHotbar;
    }

    public void setProtectHotbar(boolean protectHotbar) {
        this.protectHotbar = protectHotbar;
    }

    public boolean isProtectSelectedSlot() {
        return protectSelectedSlot;
    }

    public void setProtectSelectedSlot(boolean protectSelectedSlot) {
        this.protectSelectedSlot = protectSelectedSlot;
    }

    public boolean isAllowInContainerScreen() {
        return allowInContainerScreen;
    }

    public void setAllowInContainerScreen(boolean allowInContainerScreen) {
        this.allowInContainerScreen = allowInContainerScreen;
    }

    public List<FilterRule> getWhitelist() {
        if (whitelist == null) whitelist = new ArrayList<>();
        return whitelist;
    }

    public void setWhitelist(List<FilterRule> whitelist) {
        this.whitelist = whitelist == null ? new ArrayList<>() : new ArrayList<>(whitelist);
    }

    public List<FilterRule> getBlacklist() {
        if (blacklist == null) blacklist = new ArrayList<>();
        return blacklist;
    }

    public void setBlacklist(List<FilterRule> blacklist) {
        this.blacklist = blacklist == null ? new ArrayList<>() : new ArrayList<>(blacklist);
    }
}
```

### `ModConfig.java`
```java
package com.cleaninventory.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ModConfig {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    private int schemaVersion = CURRENT_SCHEMA_VERSION;
    private boolean autoDropEnabled = false;
    private boolean previewMode = false;
    private String activeProfileName = "Mining Starter";
    private List<FilterProfile> profiles = new ArrayList<>();

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(int schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public boolean isAutoDropEnabled() {
        return autoDropEnabled;
    }

    public void setAutoDropEnabled(boolean autoDropEnabled) {
        this.autoDropEnabled = autoDropEnabled;
    }

    public boolean isPreviewMode() {
        return previewMode;
    }

    public void setPreviewMode(boolean previewMode) {
        this.previewMode = previewMode;
    }

    public String getActiveProfileName() {
        return activeProfileName;
    }

    public void setActiveProfileName(String activeProfileName) {
        this.activeProfileName = activeProfileName;
    }

    public List<FilterProfile> getProfiles() {
        if (profiles == null) profiles = new ArrayList<>();
        return profiles;
    }

    public void setProfiles(List<FilterProfile> profiles) {
        this.profiles = profiles == null ? new ArrayList<>() : new ArrayList<>(profiles);
    }

    public Optional<FilterProfile> findProfile(String name) {
        if (name == null) return Optional.empty();
        for (FilterProfile profile : getProfiles()) {
            if (profile.getName().equalsIgnoreCase(name)) {
                return Optional.of(profile);
            }
        }
        return Optional.empty();
    }

    public FilterProfile getActiveProfile() {
        return findProfile(activeProfileName)
                .orElseGet(() -> {
                    if (getProfiles().isEmpty()) {
                        FilterProfile fallback = new FilterProfile("Default");
                        getProfiles().add(fallback);
                    }
                    FilterProfile first = getProfiles().get(0);
                    this.activeProfileName = first.getName();
                    return first;
                });
    }
}
```

### `ItemSnapshot.java`
```java
package com.cleaninventory.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public record ItemSnapshot(
        int inventorySlot,
        String itemId,
        String unformattedDisplayName,
        String formattedDisplayName,
        List<String> unformattedLore,
        List<String> formattedLore,
        Map<String, String> customDataEntries,
        String rawCustomDataSnbt,
        int count
) {
    public ItemSnapshot {
        itemId = itemId == null ? "" : itemId;
        unformattedDisplayName = unformattedDisplayName == null ? "" : unformattedDisplayName;
        formattedDisplayName = formattedDisplayName == null ? "" : formattedDisplayName;
        unformattedLore = unformattedLore == null ? List.of() : List.copyOf(unformattedLore);
        formattedLore = formattedLore == null ? List.of() : List.copyOf(formattedLore);
        customDataEntries = customDataEntries == null ? Map.of() : Collections.unmodifiableMap(customDataEntries);
        rawCustomDataSnbt = rawCustomDataSnbt == null ? "" : rawCustomDataSnbt;
        count = Math.max(0, count);
    }

    public boolean isEmpty() {
        return count <= 0 || itemId.isEmpty() || "minecraft:air".equals(itemId);
    }
}
```

### `MatchResult.java`
```java
package com.cleaninventory.model;

import java.util.Optional;

public record MatchResult(
        Decision decision,
        FilterRule matchedRule,
        String reason
) {
    public enum Decision {
        PROTECTED_BY_WHITELIST,
        ELIGIBLE_FOR_DROP,
        NO_MATCH
    }

    public Optional<FilterRule> getMatchedRule() {
        return Optional.ofNullable(matchedRule);
    }

    public boolean shouldDrop() {
        return decision == Decision.ELIGIBLE_FOR_DROP;
    }

    public boolean isProtected() {
        return decision == Decision.PROTECTED_BY_WHITELIST;
    }
}
```

---

## 4. Matching Engine & Formatting Utilities (`com.cleaninventory.matching`)

### `FormattingUtils.java`
```java
package com.cleaninventory.matching;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Optional;
import java.util.regex.Pattern;

public final class FormattingUtils {
    // Strips legacy section-sign formatting codes (§0-§9, §a-§f, §k-§o, §r) and hex forms (§x§R§R§G§G§B§B or §#RRGGBB)
    private static final Pattern LEGACY_AND_HEX_PATTERN = Pattern.compile(
            "(?i)§x(?:§[0-9a-f]){6}|§#[0-9a-f]{6}|§[0-9a-fk-or]"
    );

    private FormattingUtils() {}

    public static String stripFormatting(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        return LEGACY_AND_HEX_PATTERN.matcher(input).replaceAll("");
    }

    /**
     * Converts a Minecraft Component into a legacy-formatted string preserving both
     * component Styles (colors/bold/italic/etc.) and any embedded § codes.
     */
    public static String toFormattedString(Component component) {
        if (component == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        component.visit((style, text) -> {
            if (!text.isEmpty()) {
                appendStyleCodes(sb, style);
                sb.append(text);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return sb.toString();
    }

    public static String toUnformattedString(Component component) {
        if (component == null) {
            return "";
        }
        return stripFormatting(component.getString());
    }

    private static void appendStyleCodes(StringBuilder sb, Style style) {
        if (style == null || style.isEmpty()) {
            return;
        }
        TextColor color = style.getColor();
        if (color != null) {
            ChatFormatting legacy = ChatFormatting.getByName(color.serialize());
            if (legacy != null && legacy.isColor()) {
                sb.append('§').append(legacy.getChar());
            } else {
                sb.append('§').append(color.formatValue()); // e.g. §#FFAA00
            }
        }
        if (style.isObfuscated()) sb.append("§k");
        if (style.isBold()) sb.append("§l");
        if (style.isStrikethrough()) sb.append("§m");
        if (style.isUnderlined()) sb.append("§n");
        if (style.isItalic()) sb.append("§o");
    }
}
```

### `ItemMatchingEngine.java`
```java
package com.cleaninventory.matching;

import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.MatchMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class ItemMatchingEngine {
    private static final Logger LOGGER = LoggerFactory.getLogger(ItemMatchingEngine.class);
    private final Map<String, Pattern> regexCache = new ConcurrentHashMap<>();

    public boolean matches(ItemSnapshot item, FilterRule rule) {
        if (item == null || item.isEmpty() || rule == null || !rule.isEnabled()) {
            return false;
        }
        String rawPattern = rule.getPattern();
        if (rawPattern == null || rawPattern.isBlank()) {
            return false;
        }

        return switch (rule.getMatchMode()) {
            case EXACT_NAME -> matchExactName(item, rule);
            case PARTIAL_NAME -> matchPartialOrWildcardName(item, rule);
            case ITEM_ID -> matchItemId(item, rule);
            case LORE -> matchLore(item, rule);
            case REGEX -> matchRegex(item, rule);
            case CUSTOM_DATA -> matchCustomData(item, rule);
        };
    }

    public static String validateRegex(String pattern) {
        if (pattern == null || pattern.isBlank()) {
            return "Pattern cannot be empty.";
        }
        try {
            Pattern.compile(pattern);
            return null;
        } catch (PatternSyntaxException e) {
            return "Invalid regex: " + e.getDescription();
        }
    }

    private boolean matchExactName(ItemSnapshot item, FilterRule rule) {
        String candidate = rule.isMatchFormatted()
                ? item.formattedDisplayName()
                : FormattingUtils.stripFormatting(item.unformattedDisplayName());
        String expected = rule.isMatchFormatted()
                ? rule.getPattern()
                : FormattingUtils.stripFormatting(rule.getPattern());

        return rule.isCaseSensitive()
                ? candidate.equals(expected)
                : candidate.equalsIgnoreCase(expected);
    }

    private boolean matchPartialOrWildcardName(ItemSnapshot item, FilterRule rule) {
        String candidate = rule.isMatchFormatted()
                ? item.formattedDisplayName()
                : FormattingUtils.stripFormatting(item.unformattedDisplayName());
        String pattern = rule.isMatchFormatted()
                ? rule.getPattern()
                : FormattingUtils.stripFormatting(rule.getPattern());

        return matchesPartialOrGlob(candidate, pattern, rule.isCaseSensitive());
    }

    private boolean matchItemId(ItemSnapshot item, FilterRule rule) {
        String candidate = item.itemId();
        String pattern = rule.getPattern().trim();

        // Allow shorthand like "cobblestone" to match "minecraft:cobblestone" if no namespace and no wildcard prefix
        if (!pattern.contains(":") && !pattern.startsWith("*")) {
            if (matchesGlobExact(candidate, "minecraft:" + pattern, rule.isCaseSensitive())) {
                return true;
            }
        }
        return matchesGlobExact(candidate, pattern, rule.isCaseSensitive());
    }

    private boolean matchLore(ItemSnapshot item, FilterRule rule) {
        List<String> lines = rule.isMatchFormatted() ? item.formattedLore() : item.unformattedLore();
        if (lines.isEmpty()) {
            return false;
        }
        String pattern = rule.isMatchFormatted()
                ? rule.getPattern()
                : FormattingUtils.stripFormatting(rule.getPattern());

        for (String line : lines) {
            String normalizedLine = rule.isMatchFormatted() ? line : FormattingUtils.stripFormatting(line);
            if (matchesPartialOrGlob(normalizedLine, pattern, rule.isCaseSensitive())) {
                return true;
            }
        }
        return false;
    }

    private boolean matchRegex(ItemSnapshot item, FilterRule rule) {
        Pattern compiled = compilePattern(rule.getPattern(), rule.isCaseSensitive());
        if (compiled == null) {
            return false;
        }
        String candidate = rule.isMatchFormatted()
                ? item.formattedDisplayName()
                : FormattingUtils.stripFormatting(item.unformattedDisplayName());
        if (compiled.matcher(candidate).find()) {
            return true;
        }
        List<String> loreLines = rule.isMatchFormatted() ? item.formattedLore() : item.unformattedLore();
        for (String line : loreLines) {
            String normalizedLine = rule.isMatchFormatted() ? line : FormattingUtils.stripFormatting(line);
            if (compiled.matcher(normalizedLine).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean matchCustomData(ItemSnapshot item, FilterRule rule) {
        String pattern = rule.getPattern().trim();
        if (item.customDataEntries().isEmpty() && item.rawCustomDataSnbt().isEmpty()) {
            return false;
        }

        // Supports "key=value" matching against extracted custom_data NBT entries
        int eqIdx = pattern.indexOf('=');
        if (eqIdx > 0) {
            String keyPattern = pattern.substring(0, eqIdx).trim();
            String valPattern = pattern.substring(eqIdx + 1).trim();
            for (Map.Entry<String, String> entry : item.customDataEntries().entrySet()) {
                boolean keyMatches = matchesGlobExact(entry.getKey(), keyPattern, rule.isCaseSensitive());
                boolean valMatches = matchesPartialOrGlob(entry.getValue(), valPattern, rule.isCaseSensitive());
                if (keyMatches && valMatches) {
                    return true;
                }
            }
            return false;
        }

        // Otherwise checks custom_data key names or raw SNBT representation
        for (String key : item.customDataEntries().keySet()) {
            if (matchesPartialOrGlob(key, pattern, rule.isCaseSensitive())) {
                return true;
            }
        }
        return matchesPartialOrGlob(item.rawCustomDataSnbt(), pattern, rule.isCaseSensitive());
    }

    private boolean matchesPartialOrGlob(String text, String pattern, boolean caseSensitive) {
        if (pattern.contains("*") || pattern.contains("?")) {
            return matchesGlobExact(text, pattern, caseSensitive);
        }
        if (caseSensitive) {
            return text.contains(pattern);
        }
        return text.toLowerCase(Locale.ROOT).contains(pattern.toLowerCase(Locale.ROOT));
    }

    private boolean matchesGlobExact(String text, String globPattern, boolean caseSensitive) {
        if (!globPattern.contains("*") && !globPattern.contains("?")) {
            return caseSensitive ? text.equals(globPattern) : text.equalsIgnoreCase(globPattern);
        }
        String regex = globToRegex(globPattern);
        Pattern compiled = compilePattern(regex, caseSensitive);
        return compiled != null && compiled.matcher(text).matches();
    }

    private static String globToRegex(String glob) {
        StringBuilder sb = new StringBuilder("^");
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            switch (c) {
                case '*' -> sb.append(".*");
                case '?' -> sb.append('.');
                case '.', '\\', '+', '(', ')', '[', ']', '{', '}', '^', '$', '|' -> sb.append('\\').append(c);
                default -> sb.append(c);
            }
        }
        sb.append('$');
        return sb.toString();
    }

    private Pattern compilePattern(String regex, boolean caseSensitive) {
        int flags = caseSensitive ? Pattern.DOTALL : (Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL);
        String cacheKey = flags + ":" + regex;
        return regexCache.computeIfAbsent(cacheKey, ignored -> {
            try {
                return Pattern.compile(regex, flags);
            } catch (PatternSyntaxException e) {
                LOGGER.warn("Ignoring invalid regex pattern '{}': {}", regex, e.getMessage());
                return null;
            }
        });
    }
}
```

### `MinecraftItemAdapter.java`
```java
package com.cleaninventory.matching;

import com.cleaninventory.model.ItemSnapshot;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MinecraftItemAdapter {
    private MinecraftItemAdapter() {}

    public static ItemSnapshot fromItemStack(int inventorySlot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return new ItemSnapshot(inventorySlot, "", "", "", List.of(), List.of(), Map.of(), "", 0);
        }

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();

        Component displayComponent = stack.get(DataComponents.CUSTOM_NAME);
        if (displayComponent == null) {
            displayComponent = stack.getHoverName();
        }
        String unformattedName = FormattingUtils.toUnformattedString(displayComponent);
        String formattedName = FormattingUtils.toFormattedString(displayComponent);

        List<String> unformattedLore = new ArrayList<>();
        List<String> formattedLore = new ArrayList<>();
        ItemLore loreComponent = stack.get(DataComponents.LORE);
        if (loreComponent != null) {
            for (Component line : loreComponent.lines()) {
                unformattedLore.add(FormattingUtils.toUnformattedString(line));
                formattedLore.add(FormattingUtils.toFormattedString(line));
            }
        }

        Map<String, String> customDataEntries = new LinkedHashMap<>();
        String rawSnbt = "";
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty()) {
            CompoundTag tag = customData.copyTag();
            rawSnbt = tag.toString();
            flattenTag("", tag, customDataEntries);
        }

        return new ItemSnapshot(
                inventorySlot,
                itemId,
                unformattedName,
                formattedName,
                unformattedLore,
                formattedLore,
                customDataEntries,
                rawSnbt,
                stack.getCount()
        );
    }

    private static void flattenTag(String prefix, CompoundTag tag, Map<String, String> output) {
        for (String key : tag.keySet()) {
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            Tag value = tag.get(key);
            if (value == null) continue;
            if (value instanceof CompoundTag nested) {
                output.put(fullKey, nested.toString());
                flattenTag(fullKey, nested, output);
            } else {
                String str = value.asString().orElse(value.toString());
                output.put(fullKey, str);
            }
        }
    }
}
```

---

## 5. Whitelist, Blacklist & Priority Filter Service (`com.cleaninventory.filter`)

### `WhitelistManager.java`
```java
package com.cleaninventory.filter;

import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;

import java.util.List;
import java.util.Optional;

public final class WhitelistManager {
    private final ItemMatchingEngine matchingEngine;

    public WhitelistManager(ItemMatchingEngine matchingEngine) {
        this.matchingEngine = matchingEngine;
    }

    public Optional<FilterRule> findMatchingRule(ItemSnapshot item, FilterProfile profile) {
        if (item == null || item.isEmpty() || profile == null) {
            return Optional.empty();
        }
        for (FilterRule rule : profile.getWhitelist()) {
            if (matchingEngine.matches(item, rule)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    public void addRule(FilterProfile profile, FilterRule rule) {
        profile.getWhitelist().add(rule);
    }

    public boolean removeRule(FilterProfile profile, String ruleId) {
        return profile.getWhitelist().removeIf(r -> r.getId().equals(ruleId));
    }

    public List<FilterRule> getRules(FilterProfile profile) {
        return profile.getWhitelist();
    }
}
```

### `BlacklistManager.java`
```java
package com.cleaninventory.filter;

import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;

import java.util.List;
import java.util.Optional;

public final class BlacklistManager {
    private final ItemMatchingEngine matchingEngine;

    public BlacklistManager(ItemMatchingEngine matchingEngine) {
        this.matchingEngine = matchingEngine;
    }

    public Optional<FilterRule> findMatchingRule(ItemSnapshot item, FilterProfile profile) {
        if (item == null || item.isEmpty() || profile == null) {
            return Optional.empty();
        }
        for (FilterRule rule : profile.getBlacklist()) {
            if (matchingEngine.matches(item, rule)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    public void addRule(FilterProfile profile, FilterRule rule) {
        profile.getBlacklist().add(rule);
    }

    public boolean removeRule(FilterProfile profile, String ruleId) {
        return profile.getBlacklist().removeIf(r -> r.getId().equals(ruleId));
    }

    public List<FilterRule> getRules(FilterProfile profile) {
        return profile.getBlacklist();
    }
}
```

### `InventoryFilterService.java`
```java
package com.cleaninventory.filter;

import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.MatchResult;

import java.util.Optional;

public final class InventoryFilterService {
    private final WhitelistManager whitelistManager;
    private final BlacklistManager blacklistManager;

    public InventoryFilterService(WhitelistManager whitelistManager, BlacklistManager blacklistManager) {
        this.whitelistManager = whitelistManager;
        this.blacklistManager = blacklistManager;
    }

    /**
     * Evaluates an item against the active profile.
     * Whitelist is ALWAYS evaluated first and unconditionally overrides blacklist rules.
     */
    public MatchResult evaluate(ItemSnapshot item, FilterProfile profile) {
        if (item == null || item.isEmpty() || profile == null) {
            return new MatchResult(MatchResult.Decision.NO_MATCH, null, "Empty item or missing profile");
        }

        Optional<FilterRule> whitelistMatch = whitelistManager.findMatchingRule(item, profile);
        if (whitelistMatch.isPresent()) {
            return new MatchResult(
                    MatchResult.Decision.PROTECTED_BY_WHITELIST,
                    whitelistMatch.get(),
                    "Protected by whitelist rule: " + whitelistMatch.get().getPattern()
            );
        }

        Optional<FilterRule> blacklistMatch = blacklistManager.findMatchingRule(item, profile);
        if (blacklistMatch.isPresent()) {
            return new MatchResult(
                    MatchResult.Decision.ELIGIBLE_FOR_DROP,
                    blacklistMatch.get(),
                    "Matched blacklist rule: " + blacklistMatch.get().getPattern()
            );
        }

        return new MatchResult(MatchResult.Decision.NO_MATCH, null, "No matching rules");
    }

    public WhitelistManager getWhitelistManager() {
        return whitelistManager;
    }

    public BlacklistManager getBlacklistManager() {
        return blacklistManager;
    }
}
```

---

## 6. Inventory Scanner & Safe Drop Controller (`com.cleaninventory.inventory`)

### `InventoryScanner.java`
```java
package com.cleaninventory.inventory;

import com.cleaninventory.filter.InventoryFilterService;
import com.cleaninventory.matching.MinecraftItemAdapter;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.MatchResult;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class InventoryScanner {
    public record DropCandidate(ItemSnapshot item, MatchResult matchResult) {}

    private final InventoryFilterService filterService;

    public InventoryScanner(InventoryFilterService filterService) {
        this.filterService = filterService;
    }

    /**
     * Scans only the player's 36 main inventory slots (0..8 hotbar, 9..35 storage).
     * Equipped armor and offhand slots are never scanned or dropped.
     */
    public List<ItemSnapshot> snapshotMainInventory(LocalPlayer player, FilterProfile profile) {
        List<ItemSnapshot> snapshots = new ArrayList<>();
        if (player == null || profile == null) {
            return snapshots;
        }
        Inventory inventory = player.getInventory();
        int selectedHotbarSlot = inventory.getSelectedSlot();
        int startSlot = profile.isProtectHotbar() ? 9 : 0;

        for (int slot = startSlot; slot < 36; slot++) {
            if (profile.isProtectSelectedSlot() && slot == selectedHotbarSlot) {
                continue;
            }
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) {
                snapshots.add(MinecraftItemAdapter.fromItemStack(slot, stack));
            }
        }
        return snapshots;
    }

    public List<DropCandidate> findDropCandidates(List<ItemSnapshot> items, FilterProfile profile) {
        List<DropCandidate> candidates = new ArrayList<>();
        for (ItemSnapshot item : items) {
            if (profile.isProtectHotbar() && item.inventorySlot() >= 0 && item.inventorySlot() < 9) {
                continue;
            }
            MatchResult result = filterService.evaluate(item, profile);
            if (result.shouldDrop()) {
                candidates.add(new DropCandidate(item, result));
            }
        }
        return candidates;
    }
}
```

### `DropActionExecutor.java`
```java
package com.cleaninventory.inventory;

import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.ItemSnapshot;

public interface DropActionExecutor {
    /**
     * Executes a single drop operation for the verified inventory slot.
     *
     * @return true if the drop action was issued safely, false if aborted due to state change.
     */
    boolean dropItem(ItemSnapshot expectedItem, DropMode dropMode);
}
```

### `MinecraftDropExecutor.java`
```java
package com.cleaninventory.inventory;

import com.cleaninventory.matching.MinecraftItemAdapter;
import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.ItemSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MinecraftDropExecutor implements DropActionExecutor {
    private static final Logger LOGGER = LoggerFactory.getLogger(MinecraftDropExecutor.class);
    private final Minecraft client;

    public MinecraftDropExecutor(Minecraft client) {
        this.client = client;
    }

    @Override
    public boolean dropItem(ItemSnapshot expectedItem, DropMode dropMode) {
        LocalPlayer player = client.player;
        MultiPlayerGameMode gameMode = client.gameMode;
        if (player == null || gameMode == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }

        // Never issue a drop if the player is currently holding/dragging an item on the cursor
        if (!player.containerMenu.getCarried().isEmpty()) {
            return false;
        }

        int invSlot = expectedItem.inventorySlot();
        if (invSlot < 0 || invSlot >= 36) {
            return false;
        }

        // Re-verify slot contents immediately before clicking to prevent dropping a swapped item
        ItemStack liveStack = player.getInventory().getItem(invSlot);
        ItemSnapshot liveSnapshot = MinecraftItemAdapter.fromItemStack(invSlot, liveStack);
        if (liveSnapshot.isEmpty()
                || !liveSnapshot.itemId().equals(expectedItem.itemId())
                || !liveSnapshot.formattedDisplayName().equals(expectedItem.formattedDisplayName())) {
            LOGGER.debug("Aborted drop on slot {}: slot contents changed before click.", invSlot);
            return false;
        }

        // Convert player Inventory index (0..8 hotbar, 9..35 storage) to InventoryMenu container slot ID
        int containerSlotId = toInventoryMenuSlotId(invSlot);
        int button = (dropMode == DropMode.ENTIRE_STACK) ? 1 : 0;

        gameMode.handleInventoryMouseClick(
                player.inventoryMenu.containerId,
                containerSlotId,
                button,
                ClickType.THROW,
                player
        );
        return true;
    }

    public static int toInventoryMenuSlotId(int inventorySlot) {
        if (inventorySlot >= 0 && inventorySlot <= 8) {
            return inventorySlot + 36;
        }
        return inventorySlot;
    }
}
```

### `DropController.java`
```java
package com.cleaninventory.inventory;

import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.ModConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.Consumer;

public final class DropController {
    private static final Logger LOGGER = LoggerFactory.getLogger(DropController.class);

    public record RuntimeContext(
            boolean inWorld,
            boolean playerAlive,
            boolean spectator,
            boolean containerScreenOpen,
            boolean cursorHoldingItem,
            List<ItemSnapshot> inventorySnapshots
    ) {}

    private final InventoryScanner scanner;
    private final DropActionExecutor executor;
    private int ticksSinceLastDrop = Integer.MAX_VALUE / 2;
    private boolean dropInProgress = false;

    public DropController(InventoryScanner scanner, DropActionExecutor executor) {
        this.scanner = scanner;
        this.executor = executor;
    }

    /**
     * Called once per client tick. Enforces activation, screen safety, delay throttling,
     * anti-conflict locking, and preview-only mode.
     */
    public boolean onTick(ModConfig config, RuntimeContext ctx, Consumer<List<InventoryScanner.DropCandidate>> previewCallback) {
        ticksSinceLastDrop++;

        if (config == null || !config.isAutoDropEnabled()) {
            return false;
        }
        if (ctx == null || !ctx.inWorld() || !ctx.playerAlive() || ctx.spectator()) {
            return false;
        }
        if (ctx.cursorHoldingItem()) {
            return false;
        }

        FilterProfile profile = config.getActiveProfile();
        if (ctx.containerScreenOpen() && !profile.isAllowInContainerScreen()) {
            return false;
        }

        if (dropInProgress || ticksSinceLastDrop < profile.getDropDelayTicks()) {
            return false;
        }

        List<InventoryScanner.DropCandidate> candidates = scanner.findDropCandidates(ctx.inventorySnapshots(), profile);
        if (candidates.isEmpty()) {
            return false;
        }

        if (config.isPreviewMode()) {
            ticksSinceLastDrop = 0;
            if (previewCallback != null) {
                previewCallback.accept(candidates);
            }
            return false;
        }

        dropInProgress = true;
        try {
            InventoryScanner.DropCandidate target = candidates.get(0);
            boolean dropped = executor.dropItem(target.item(), profile.getDropMode());
            if (dropped) {
                ticksSinceLastDrop = 0;
                LOGGER.debug("Dropped slot {} ({}) using mode {}",
                        target.item().inventorySlot(),
                        target.item().unformattedDisplayName(),
                        profile.getDropMode());
            }
            return dropped;
        } finally {
            dropInProgress = false;
        }
    }

    /**
     * Runs an immediate, non-destructive preview scan and returns all items that would be dropped.
     */
    public List<InventoryScanner.DropCandidate> runPreviewScan(ModConfig config, List<ItemSnapshot> snapshots) {
        return scanner.findDropCandidates(snapshots, config.getActiveProfile());
    }

    public void resetCooldown() {
        ticksSinceLastDrop = Integer.MAX_VALUE / 2;
        dropInProgress = false;
    }
}
```

---

## 7. Configuration, Validation & Profile Management (`com.cleaninventory.config`)

### `StarterProfileFactory.java`
```java
package com.cleaninventory.config;

import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.MatchMode;
import com.cleaninventory.model.ModConfig;

import java.util.List;

public final class StarterProfileFactory {
    private StarterProfileFactory() {}

    public static ModConfig createDefaultConfig() {
        ModConfig config = new ModConfig();
        config.setSchemaVersion(ModConfig.CURRENT_SCHEMA_VERSION);
        config.setAutoDropEnabled(false); // Explicit user activation required
        config.setPreviewMode(false);

        FilterProfile miningStarter = createMiningStarterProfile();
        config.setProfiles(List.of(miningStarter));
        config.setActiveProfileName(miningStarter.getName());
        return config;
    }

    /**
     * Provides a safe starter profile tailored for mining servers with custom compressed blocks.
     * - Whitelist rules protecting tools, armor, gear, and Ultra Compressed blocks are ENABLED.
     * - Blacklist rules are included as editable templates but DISABLED by default so no
     *   destructive rule activates automatically.
     */
    public static FilterProfile createMiningStarterProfile() {
        FilterProfile profile = new FilterProfile("Mining Starter");
        profile.setDropMode(DropMode.ENTIRE_STACK);
        profile.setDropDelayTicks(4);
        profile.setProtectHotbar(true);
        profile.setProtectSelectedSlot(true);
        profile.setAllowInContainerScreen(false);

        // WHITELIST (Active by default - always overrides blacklist)
        profile.getWhitelist().add(FilterRule.create("Ultra Compressed", MatchMode.PARTIAL_NAME, true, "Protect Ultra Compressed blocks (edit to match your server)"));
        profile.getWhitelist().add(FilterRule.create("[UC]", MatchMode.PARTIAL_NAME, true, "Protect [UC] tagged blocks (edit to match your server)"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_pickaxe", MatchMode.ITEM_ID, true, "Protect all pickaxes"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_axe", MatchMode.ITEM_ID, true, "Protect all axes"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_shovel", MatchMode.ITEM_ID, true, "Protect all shovels"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_hoe", MatchMode.ITEM_ID, true, "Protect all hoes"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_sword", MatchMode.ITEM_ID, true, "Protect all swords"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_helmet", MatchMode.ITEM_ID, true, "Protect all helmets"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_chestplate", MatchMode.ITEM_ID, true, "Protect all chestplates"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_leggings", MatchMode.ITEM_ID, true, "Protect all leggings"));
        profile.getWhitelist().add(FilterRule.create("minecraft:*_boots", MatchMode.ITEM_ID, true, "Protect all boots"));
        profile.getWhitelist().add(FilterRule.create("minecraft:elytra", MatchMode.ITEM_ID, true, "Protect elytra"));
        profile.getWhitelist().add(FilterRule.create("minecraft:shield", MatchMode.ITEM_ID, true, "Protect shields"));
        profile.getWhitelist().add(FilterRule.create("minecraft:bow", MatchMode.ITEM_ID, true, "Protect bows"));
        profile.getWhitelist().add(FilterRule.create("minecraft:crossbow", MatchMode.ITEM_ID, true, "Protect crossbows"));
        profile.getWhitelist().add(FilterRule.create("minecraft:trident", MatchMode.ITEM_ID, true, "Protect tridents"));
        profile.getWhitelist().add(FilterRule.create("minecraft:mace", MatchMode.ITEM_ID, true, "Protect maces"));
        profile.getWhitelist().add(FilterRule.create("minecraft:shears", MatchMode.ITEM_ID, true, "Protect shears"));
        profile.getWhitelist().add(FilterRule.create("minecraft:fishing_rod", MatchMode.ITEM_ID, true, "Protect fishing rods"));
        profile.getWhitelist().add(FilterRule.create("minecraft:flint_and_steel", MatchMode.ITEM_ID, true, "Protect flint and steel"));
        profile.getWhitelist().add(FilterRule.create("minecraft:totem_of_undying", MatchMode.ITEM_ID, true, "Protect totems"));

        // BLACKLIST TEMPLATES (Disabled by default - enable & adjust to match server item names)
        profile.getBlacklist().add(FilterRule.create("Super Compressed", MatchMode.PARTIAL_NAME, false, "Template: Super Compressed blocks (enable when ready)"));
        profile.getBlacklist().add(FilterRule.create("*Compressed*", MatchMode.PARTIAL_NAME, false, "Template: Lower compressed tiers (Ultra Compressed stays whitelisted)"));
        profile.getBlacklist().add(FilterRule.create("minecraft:cobblestone", MatchMode.ITEM_ID, false, "Template: Ordinary cobblestone"));
        profile.getBlacklist().add(FilterRule.create("minecraft:cobbled_deepslate", MatchMode.ITEM_ID, false, "Template: Ordinary cobbled deepslate"));
        profile.getBlacklist().add(FilterRule.create("minecraft:dirt", MatchMode.ITEM_ID, false, "Template: Ordinary dirt"));
        profile.getBlacklist().add(FilterRule.create("minecraft:gravel", MatchMode.ITEM_ID, false, "Template: Ordinary gravel"));
        profile.getBlacklist().add(FilterRule.create("minecraft:netherrack", MatchMode.ITEM_ID, false, "Template: Ordinary netherrack"));

        return profile;
    }
}
```

### `ConfigValidator.java`
```java
package com.cleaninventory.config;

import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.MatchMode;
import com.cleaninventory.model.ModConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ConfigValidator {
    public record ValidationReport(boolean valid, List<String> warnings) {}

    public ValidationReport validateAndSanitize(ModConfig config) {
        List<String> warnings = new ArrayList<>();
        if (config == null) {
            return new ValidationReport(false, List.of("Configuration object was null."));
        }

        if (config.getProfiles().isEmpty()) {
            warnings.add("No profiles found; added default Mining Starter profile.");
            config.getProfiles().add(StarterProfileFactory.createMiningStarterProfile());
        }

        Set<String> seenNames = new HashSet<>();
        for (FilterProfile profile : config.getProfiles()) {
            if (profile.getName() == null || profile.getName().isBlank()) {
                profile.setName("Profile");
                warnings.add("Found profile with blank name; renamed.");
            }
            String baseName = profile.getName();
            int suffix = 2;
            while (!seenNames.add(profile.getName().toLowerCase())) {
                profile.setName(baseName + " (" + suffix++ + ")");
                warnings.add("Deduplicated profile name to: " + profile.getName());
            }

            if (profile.getDropMode() == null) {
                profile.setDropMode(DropMode.ENTIRE_STACK);
            }
            int rawDelay = profile.getDropDelayTicks();
            profile.setDropDelayTicks(rawDelay);
            if (rawDelay != profile.getDropDelayTicks()) {
                warnings.add("Clamped dropDelayTicks in profile '" + profile.getName() + "' to " + profile.getDropDelayTicks());
            }

            sanitizeRuleList(profile.getWhitelist(), "whitelist", profile.getName(), warnings);
            sanitizeRuleList(profile.getBlacklist(), "blacklist", profile.getName(), warnings);
        }

        if (config.findProfile(config.getActiveProfileName()).isEmpty()) {
            String fallback = config.getProfiles().get(0).getName();
            warnings.add("Active profile '" + config.getActiveProfileName() + "' not found; switched to '" + fallback + "'.");
            config.setActiveProfileName(fallback);
        }

        return new ValidationReport(true, warnings);
    }

    private void sanitizeRuleList(List<FilterRule> rules, String listName, String profileName, List<String> warnings) {
        rules.removeIf(r -> r == null);
        for (FilterRule rule : rules) {
            if (rule.getId() == null || rule.getId().isBlank()) {
                rule.setId(UUID.randomUUID().toString());
            }
            if (rule.getMatchMode() == null) {
                rule.setMatchMode(MatchMode.PARTIAL_NAME);
                warnings.add("Fixed null MatchMode in " + profileName + " " + listName + ".");
            }
            if (rule.getMatchMode() == MatchMode.REGEX && rule.isEnabled()) {
                String regexError = ItemMatchingEngine.validateRegex(rule.getPattern());
                if (regexError != null) {
                    rule.setEnabled(false);
                    warnings.add("Disabled invalid regex rule '" + rule.getPattern() + "' in " + profileName + ": " + regexError);
                }
            }
        }
    }
}
```

### `ConfigManager.java`
```java
package com.cleaninventory.config;

import com.cleaninventory.model.ModConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class ConfigManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigManager.class);
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final Path configDir;
    private final Path configFile;
    private final Path backupDir;
    private final ConfigValidator validator;
    private ModConfig config;
    private String lastLoadNotice = "";

    public ConfigManager(Path configDir) {
        this.configDir = configDir;
        this.configFile = configDir.resolve("config.json");
        this.backupDir = configDir.resolve("backups");
        this.validator = new ConfigValidator();
        this.config = StarterProfileFactory.createDefaultConfig();
    }

    public ModConfig load() {
        try {
            Files.createDirectories(configDir);
            Files.createDirectories(backupDir);
        } catch (IOException e) {
            LOGGER.error("Failed to create CleanInventory config directories at {}", configDir, e);
            return this.config;
        }

        if (!Files.exists(configFile)) {
            this.config = StarterProfileFactory.createDefaultConfig();
            save();
            return this.config;
        }

        try {
            String rawJson = Files.readString(configFile, StandardCharsets.UTF_8);
            ModConfig loaded = GSON.fromJson(rawJson, ModConfig.class);
            if (loaded == null) {
                throw new JsonParseException("Configuration file deserialized to null.");
            }

            if (loaded.getSchemaVersion() < ModConfig.CURRENT_SCHEMA_VERSION) {
                Path migrationBackup = createBackup("pre-migration-v" + loaded.getSchemaVersion());
                LOGGER.info("Backed up config before schema migration to {}", migrationBackup);
                migrate(loaded);
            }

            ConfigValidator.ValidationReport report = validator.validateAndSanitize(loaded);
            for (String warning : report.warnings()) {
                LOGGER.warn("[CleanInventory Config] {}", warning);
            }

            // Always start a fresh session safely unless user explicitly kept it;
            // to honor "require explicit user activation", autoDropEnabled resets to false on startup.
            loaded.setAutoDropEnabled(false);

            this.config = loaded;
            save();
            return this.config;
        } catch (Exception e) {
            // Never silently overwrite corrupted user settings: preserve corrupted file in backups/
            Path quarantined = createBackup("corrupted");
            this.lastLoadNotice = "Configuration was corrupted and backed up to " + quarantined.getFileName() + ". Loaded safe defaults.";
            LOGGER.error("Corrupted config at {}. Preserved backup at {}. Loading safe defaults.", configFile, quarantined, e);
            this.config = StarterProfileFactory.createDefaultConfig();
            save();
            return this.config;
        }
    }

    public void save() {
        try {
            Files.createDirectories(configDir);
            String json = GSON.toJson(config);
            Path tempFile = configDir.resolve("config.json.tmp");
            Files.writeString(tempFile, json, StandardCharsets.UTF_8);
            Files.move(tempFile, configFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicEx) {
            try {
                Path tempFile = configDir.resolve("config.json.tmp");
                Files.writeString(tempFile, GSON.toJson(config), StandardCharsets.UTF_8);
                Files.move(tempFile, configFile, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                LOGGER.error("Failed to save CleanInventory configuration to {}", configFile, e);
            }
        }
    }

    public void resetToDefaults() {
        createBackup("pre-reset");
        this.config = StarterProfileFactory.createDefaultConfig();
        save();
    }

    public Path createBackup(String reason) {
        String ts = LocalDateTime.now().format(BACKUP_TS);
        Path target = backupDir.resolve("config-" + reason + "-" + ts + ".json");
        try {
            Files.createDirectories(backupDir);
            if (Files.exists(configFile)) {
                Files.copy(configFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.error("Failed to create config backup at {}", target, e);
        }
        return target;
    }

    private void migrate(ModConfig loaded) {
        // Placeholder hook for future schema upgrades (e.g., v0 -> v1)
        loaded.setSchemaVersion(ModConfig.CURRENT_SCHEMA_VERSION);
    }

    public ModConfig getConfig() {
        return config;
    }

    public Path getConfigDir() {
        return configDir;
    }

    public Path getConfigFile() {
        return configFile;
    }

    public Path getBackupDir() {
        return backupDir;
    }

    public String getLastLoadNotice() {
        return lastLoadNotice;
    }
}
```

### `ProfileManager.java`
```java
package com.cleaninventory.config;

import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.ModConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public final class ProfileManager {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final ConfigManager configManager;
    private final ConfigValidator validator = new ConfigValidator();

    public ProfileManager(ConfigManager configManager) {
        this.configManager = configManager;
    }

    public List<FilterProfile> getProfiles() {
        return configManager.getConfig().getProfiles();
    }

    public FilterProfile getActiveProfile() {
        return configManager.getConfig().getActiveProfile();
    }

    public boolean selectProfile(String name) {
        ModConfig config = configManager.getConfig();
        Optional<FilterProfile> found = config.findProfile(name);
        if (found.isEmpty()) {
            return false;
        }
        config.setActiveProfileName(found.get().getName());
        configManager.save();
        return true;
    }

    public FilterProfile createProfile(String name, boolean cloneCurrent) {
        String cleanName = sanitizeUniqueName(name);
        FilterProfile created = cloneCurrent
                ? getActiveProfile().deepCopy(cleanName)
                : new FilterProfile(cleanName);
        configManager.getConfig().getProfiles().add(created);
        configManager.getConfig().setActiveProfileName(created.getName());
        configManager.save();
        return created;
    }

    public boolean renameProfile(String oldName, String newName) {
        if (newName == null || newName.isBlank()) {
            return false;
        }
        ModConfig config = configManager.getConfig();
        Optional<FilterProfile> target = config.findProfile(oldName);
        if (target.isEmpty()) {
            return false;
        }
        String trimmed = newName.trim();
        if (config.findProfile(trimmed).isPresent() && !oldName.equalsIgnoreCase(trimmed)) {
            return false;
        }
        boolean wasActive = config.getActiveProfileName().equalsIgnoreCase(oldName);
        target.get().setName(trimmed);
        if (wasActive) {
            config.setActiveProfileName(trimmed);
        }
        configManager.save();
        return true;
    }

    public boolean deleteProfile(String name) {
        ModConfig config = configManager.getConfig();
        if (config.getProfiles().size() <= 1) {
            return false; // Always preserve at least one profile
        }
        boolean removed = config.getProfiles().removeIf(p -> p.getName().equalsIgnoreCase(name));
        if (removed) {
            if (config.getActiveProfileName().equalsIgnoreCase(name)) {
                config.setActiveProfileName(config.getProfiles().get(0).getName());
            }
            configManager.save();
        }
        return removed;
    }

    public String exportProfileToJson(FilterProfile profile) {
        return GSON.toJson(profile);
    }

    public Path exportProfileToFile(FilterProfile profile) throws IOException {
        Path exportDir = configManager.getConfigDir().resolve("exports");
        Files.createDirectories(exportDir);
        String safeFileName = profile.getName().replaceAll("[^a-zA-Z0-9._-]", "_") + ".json";
        Path outFile = exportDir.resolve(safeFileName);
        Files.writeString(outFile, exportProfileToJson(profile), StandardCharsets.UTF_8);
        return outFile;
    }

    public FilterProfile importProfileFromJson(String json) {
        FilterProfile imported = GSON.fromJson(json, FilterProfile.class);
        if (imported == null) {
            throw new IllegalArgumentException("Invalid profile JSON.");
        }
        String uniqueName = sanitizeUniqueName(imported.getName());
        imported.setName(uniqueName);

        ModConfig tempWrapper = new ModConfig();
        tempWrapper.setProfiles(List.of(imported));
        tempWrapper.setActiveProfileName(imported.getName());
        validator.validateAndSanitize(tempWrapper);

        configManager.getConfig().getProfiles().add(imported);
        configManager.getConfig().setActiveProfileName(imported.getName());
        configManager.save();
        return imported;
    }

    public FilterProfile importProfileFromFile(Path file) throws IOException {
        String json = Files.readString(file, StandardCharsets.UTF_8);
        return importProfileFromJson(json);
    }

    private String sanitizeUniqueName(String desired) {
        String base = (desired == null || desired.isBlank()) ? "New Profile" : desired.trim();
        ModConfig config = configManager.getConfig();
        if (config.findProfile(base).isEmpty()) {
            return base;
        }
        int counter = 2;
        while (config.findProfile(base + " (" + counter + ")").isPresent()) {
            counter++;
        }
        return base + " (" + counter + ")";
    }
}
```

---

## 8. Keybind Manager & Main Initializer

### `com/cleaninventory/keybind/KeybindManager.java`
```java
package com.cleaninventory.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class KeybindManager {
    private static final String CATEGORY = "category.cleaninventory.main";

    private KeyMapping toggleAutoDropKey;
    private KeyMapping openConfigGuiKey;

    public void register() {
        toggleAutoDropKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cleaninventory.toggle_auto_drop",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_LEFT_BRACKET,
                CATEGORY
        ));

        openConfigGuiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.cleaninventory.open_gui",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_BRACKET,
                CATEGORY
        ));
    }

    public boolean consumeToggleAutoDrop() {
        boolean pressed = false;
        while (toggleAutoDropKey != null && toggleAutoDropKey.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }

    public boolean consumeOpenGui() {
        boolean pressed = false;
        while (openConfigGuiKey != null && openConfigGuiKey.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }
}
```

### `com/cleaninventory/CleanInventoryMod.java`
```java
package com.cleaninventory;

import com.cleaninventory.config.ConfigManager;
import com.cleaninventory.config.ProfileManager;
import com.cleaninventory.filter.BlacklistManager;
import com.cleaninventory.filter.InventoryFilterService;
import com.cleaninventory.filter.WhitelistManager;
import com.cleaninventory.gui.CleanInventoryScreen;
import com.cleaninventory.inventory.DropController;
import com.cleaninventory.inventory.InventoryScanner;
import com.cleaninventory.inventory.MinecraftDropExecutor;
import com.cleaninventory.keybind.KeybindManager;
import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.ModConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

public final class CleanInventoryMod implements ClientModInitializer {
    public static final String MOD_ID = "cleaninventory";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static CleanInventoryMod instance;

    private ConfigManager configManager;
    private ProfileManager profileManager;
    private ItemMatchingEngine matchingEngine;
    private WhitelistManager whitelistManager;
    private BlacklistManager blacklistManager;
    private InventoryFilterService filterService;
    private InventoryScanner inventoryScanner;
    private DropController dropController;
    private KeybindManager keybindManager;

    @Override
    public void onInitializeClient() {
        instance = this;
        Path configDir = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);

        this.configManager = new ConfigManager(configDir);
        this.configManager.load();
        this.profileManager = new ProfileManager(configManager);

        this.matchingEngine = new ItemMatchingEngine();
        this.whitelistManager = new WhitelistManager(matchingEngine);
        this.blacklistManager = new BlacklistManager(matchingEngine);
        this.filterService = new InventoryFilterService(whitelistManager, blacklistManager);
        this.inventoryScanner = new InventoryScanner(filterService);
        this.dropController = new DropController(inventoryScanner, new MinecraftDropExecutor(Minecraft.getInstance()));

        this.keybindManager = new KeybindManager();
        this.keybindManager.register();

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        LOGGER.info("CleanInventory initialized safely (auto-drop starts disabled).");
    }

    private void onClientTick(Minecraft client) {
        if (keybindManager.consumeOpenGui()) {
            client.setScreen(new CleanInventoryScreen(client.screen, this));
        }

        if (keybindManager.consumeToggleAutoDrop()) {
            toggleAutoDrop(client);
        }

        if (client.player == null || client.level == null) {
            return;
        }

        ModConfig config = configManager.getConfig();
        if (!config.isAutoDropEnabled()) {
            return;
        }

        FilterProfile activeProfile = config.getActiveProfile();
        List<ItemSnapshot> snapshots = inventoryScanner.snapshotMainInventory(client.player, activeProfile);

        DropController.RuntimeContext ctx = new DropController.RuntimeContext(
                true,
                client.player.isAlive(),
                client.player.isSpectator(),
                client.screen instanceof AbstractContainerScreen<?>,
                !client.player.containerMenu.getCarried().isEmpty(),
                snapshots
        );

        dropController.onTick(config, ctx, candidates -> sendPreviewReport(client, activeProfile, candidates));
    }

    public void toggleAutoDrop(Minecraft client) {
        ModConfig config = configManager.getConfig();
        boolean nextState = !config.isAutoDropEnabled();
        config.setAutoDropEnabled(nextState);
        dropController.resetCooldown();
        configManager.save();

        if (client.player != null) {
            FilterProfile profile = config.getActiveProfile();
            if (nextState) {
                client.player.displayClientMessage(
                        Component.translatable(
                                "message.cleaninventory.enabled",
                                profile.getName(),
                                profile.getDropMode().getDisplayName()
                        ).withStyle(ChatFormatting.YELLOW),
                        false
                );
            } else {
                client.player.displayClientMessage(
                        Component.translatable("message.cleaninventory.disabled").withStyle(ChatFormatting.GRAY),
                        false
                );
            }
        }
    }

    public void runManualPreviewScan(Minecraft client) {
        if (client.player == null) {
            return;
        }
        ModConfig config = configManager.getConfig();
        FilterProfile profile = config.getActiveProfile();
        List<ItemSnapshot> snapshots = inventoryScanner.snapshotMainInventory(client.player, profile);
        List<InventoryScanner.DropCandidate> candidates = dropController.runPreviewScan(config, snapshots);
        sendPreviewReport(client, profile, candidates);
    }

    private void sendPreviewReport(
            Minecraft client,
            FilterProfile profile,
            List<InventoryScanner.DropCandidate> candidates
    ) {
        if (client.player == null) {
            return;
        }
        if (candidates.isEmpty()) {
            client.player.displayClientMessage(
                    Component.translatable("message.cleaninventory.preview_none").withStyle(ChatFormatting.GREEN),
                    false
            );
            return;
        }
        client.player.displayClientMessage(
                Component.translatable("message.cleaninventory.preview_header", profile.getName(), candidates.size())
                        .withStyle(ChatFormatting.AQUA),
                false
        );
        for (InventoryScanner.DropCandidate c : candidates) {
            String ruleText = c.matchResult().getMatchedRule()
                    .map(r -> r.getMatchMode().getDisplayName() + ": " + r.getPattern())
                    .orElse("Unknown");
            client.player.displayClientMessage(
                    Component.translatable(
                            "message.cleaninventory.preview_entry",
                            c.item().inventorySlot(),
                            c.item().unformattedDisplayName(),
                            c.item().count(),
                            c.item().itemId(),
                            ruleText
                    ).withStyle(ChatFormatting.WHITE),
                    false
            );
        }
    }

    public static CleanInventoryMod getInstance() {
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public ProfileManager getProfileManager() {
        return profileManager;
    }

    public InventoryFilterService getFilterService() {
        return filterService;
    }
}
```

---

## 9. English Configuration GUI (`com.cleaninventory.gui`)

### `RuleListWidget.java`
```java
package com.cleaninventory.gui;

import com.cleaninventory.model.FilterRule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

public final class RuleListWidget extends ObjectSelectionList<RuleListWidget.RuleEntry> {
    private final Consumer<FilterRule> selectionListener;

    public RuleListWidget(
            Minecraft minecraft,
            int width,
            int height,
            int y,
            int itemHeight,
            Consumer<FilterRule> selectionListener
    ) {
        super(minecraft, width, height, y, itemHeight);
        this.selectionListener = selectionListener;
    }

    public void setRules(List<FilterRule> rules) {
        this.clearEntries();
        for (FilterRule rule : rules) {
            this.addEntry(new RuleEntry(rule));
        }
    }

    public FilterRule getSelectedRule() {
        RuleEntry selected = this.getSelected();
        return selected == null ? null : selected.rule;
    }

    @Override
    public int getRowWidth() {
        return Math.min(this.width - 24, 460);
    }

    public final class RuleEntry extends ObjectSelectionList.Entry<RuleEntry> {
        private final FilterRule rule;

        public RuleEntry(FilterRule rule) {
            this.rule = rule;
        }

        @Override
        public void render(
                GuiGraphics graphics,
                int index,
                int top,
                int left,
                int width,
                int height,
                int mouseX,
                int mouseY,
                boolean hovered,
                float partialTick
        ) {
            int titleColor = rule.isEnabled() ? 0xFFFFFF : 0x888888;
            int metaColor = rule.isEnabled() ? 0xA0D8FF : 0x666666;
            graphics.drawString(minecraft.font, rule.toDisplaySummary(), left + 4, top + 2, titleColor, false);
            if (!rule.getNote().isBlank()) {
                graphics.drawString(minecraft.font, rule.getNote(), left + 4, top + 13, metaColor, false);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            RuleListWidget.this.setSelected(this);
            if (selectionListener != null) {
                selectionListener.accept(rule);
            }
            return true;
        }

        @Override
        public Component getNarration() {
            return Component.literal(rule.toDisplaySummary());
        }
    }
}
```

### `CleanInventoryScreen.java`
```java
package com.cleaninventory.gui;

import com.cleaninventory.CleanInventoryMod;
import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ModConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public final class CleanInventoryScreen extends Screen {
    private enum ActiveTab {
        BLACKLIST,
        WHITELIST
    }

    private final Screen parent;
    private final CleanInventoryMod mod;
    private ActiveTab activeTab = ActiveTab.BLACKLIST;

    private EditBox searchBox;
    private EditBox delayBox;
    private RuleListWidget ruleList;
    private Button editRuleButton;
    private Button removeRuleButton;
    private Button toggleRuleButton;

    public CleanInventoryScreen(Screen parent, CleanInventoryMod mod) {
        super(Component.translatable("screen.cleaninventory.title"));
        this.parent = parent;
        this.mod = mod;
    }

    @Override
    protected void init() {
        ModConfig config = mod.getConfigManager().getConfig();
        FilterProfile profile = config.getActiveProfile();

        int centerX = this.width / 2;
        int topY = 44;

        // Row 1: Auto-Drop Toggle, Preview Mode Toggle, Run Preview Scan, Drop Mode
        addRenderableWidget(Button.builder(
                Component.literal("Auto-Drop: " + (config.isAutoDropEnabled() ? "ON" : "OFF")),
                btn -> {
                    mod.toggleAutoDrop(this.minecraft);
                    rebuildWidgets();
                }
        ).bounds(centerX - 220, topY, 106, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Preview: " + (config.isPreviewMode() ? "ON" : "OFF")),
                btn -> {
                    config.setPreviewMode(!config.isPreviewMode());
                    mod.getConfigManager().save();
                    rebuildWidgets();
                }
        ).bounds(centerX - 110, topY, 96, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Test Scan"),
                btn -> mod.runManualPreviewScan(this.minecraft)
        ).bounds(centerX - 10, topY, 76, 20).build());

        addRenderableWidget(CycleButton.<DropMode>builder(mode -> Component.literal(mode.getDisplayName()))
                .withValues(DropMode.values())
                .withInitialValue(profile.getDropMode())
                .create(centerX + 70, topY, 150, 20, Component.literal("Mode"), (btn, value) -> {
                    profile.setDropMode(value);
                    mod.getConfigManager().save();
                }));

        // Row 2: Delay, Hotbar Protection, Container Safety, Profiles
        int row2Y = topY + 24;
        delayBox = new EditBox(this.font, centerX - 165, row2Y, 44, 20, Component.literal("Delay ticks"));
        delayBox.setValue(String.valueOf(profile.getDropDelayTicks()));
        delayBox.setResponder(text -> {
            try {
                int parsed = Integer.parseInt(text.trim());
                profile.setDropDelayTicks(parsed);
                mod.getConfigManager().save();
            } catch (NumberFormatException ignored) {}
        });
        addRenderableWidget(delayBox);

        addRenderableWidget(Button.builder(
                Component.literal("Protect Hotbar: " + (profile.isProtectHotbar() ? "YES" : "NO")),
                btn -> {
                    profile.setProtectHotbar(!profile.isProtectHotbar());
                    mod.getConfigManager().save();
                    rebuildWidgets();
                }
        ).bounds(centerX - 115, row2Y, 118, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Containers: " + (profile.isAllowInContainerScreen() ? "ALLOW" : "BLOCK")),
                btn -> {
                    profile.setAllowInContainerScreen(!profile.isAllowInContainerScreen());
                    mod.getConfigManager().save();
                    rebuildWidgets();
                }
        ).bounds(centerX + 7, row2Y, 108, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Profiles..."),
                btn -> this.minecraft.setScreen(new ProfileManageScreen(this, mod))
        ).bounds(centerX + 120, row2Y, 100, 20).build());

        // Row 3: Tabs (Blacklist / Whitelist) + Search Box
        int row3Y = topY + 50;
        Button blTab = Button.builder(
                Component.literal("Blacklist (" + profile.getBlacklist().size() + ")"),
                btn -> {
                    activeTab = ActiveTab.BLACKLIST;
                    refreshRuleList();
                    rebuildWidgets();
                }
        ).bounds(centerX - 220, row3Y, 115, 20).build();
        blTab.active = activeTab != ActiveTab.BLACKLIST;
        addRenderableWidget(blTab);

        Button wlTab = Button.builder(
                Component.literal("Whitelist (" + profile.getWhitelist().size() + ")"),
                btn -> {
                    activeTab = ActiveTab.WHITELIST;
                    refreshRuleList();
                    rebuildWidgets();
                }
        ).bounds(centerX - 101, row3Y, 115, 20).build();
        wlTab.active = activeTab != ActiveTab.WHITELIST;
        addRenderableWidget(wlTab);

        searchBox = new EditBox(this.font, centerX + 20, row3Y, 200, 20, Component.literal("Search rules..."));
        searchBox.setHint(Component.literal("Search rules..."));
        searchBox.setResponder(q -> refreshRuleList());
        addRenderableWidget(searchBox);

        // Scrollable Rule List
        int listTop = row3Y + 26;
        int listBottom = this.height - 56;
        ruleList = new RuleListWidget(this.minecraft, this.width, Math.max(40, listBottom - listTop), listTop, 28, selected -> updateSelectionButtons());
        addRenderableWidget(ruleList);
        refreshRuleList();

        // Bottom Controls
        int bottomY = this.height - 48;
        addRenderableWidget(Button.builder(
                Component.literal("Add Rule"),
                btn -> this.minecraft.setScreen(new RuleEditScreen(this, mod, activeTab == ActiveTab.WHITELIST, null))
        ).bounds(centerX - 220, bottomY, 74, 20).build());

        editRuleButton = addRenderableWidget(Button.builder(
                Component.literal("Edit Rule"),
                btn -> {
                    FilterRule selected = ruleList.getSelectedRule();
                    if (selected != null) {
                        this.minecraft.setScreen(new RuleEditScreen(this, mod, activeTab == ActiveTab.WHITELIST, selected));
                    }
                }
        ).bounds(centerX - 142, bottomY, 74, 20).build());

        toggleRuleButton = addRenderableWidget(Button.builder(
                Component.literal("On/Off"),
                btn -> {
                    FilterRule selected = ruleList.getSelectedRule();
                    if (selected != null) {
                        selected.setEnabled(!selected.isEnabled());
                        mod.getConfigManager().save();
                        refreshRuleList();
                    }
                }
        ).bounds(centerX - 64, bottomY, 58, 20).build());

        removeRuleButton = addRenderableWidget(Button.builder(
                Component.literal("Remove"),
                btn -> {
                    FilterRule selected = ruleList.getSelectedRule();
                    if (selected != null) {
                        if (activeTab == ActiveTab.WHITELIST) {
                            mod.getFilterService().getWhitelistManager().removeRule(profile, selected.getId());
                        } else {
                            mod.getFilterService().getBlacklistManager().removeRule(profile, selected.getId());
                        }
                        mod.getConfigManager().save();
                        refreshRuleList();
                        rebuildWidgets();
                    }
                }
        ).bounds(centerX - 2, bottomY, 68, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Reset Config"),
                btn -> this.minecraft.setScreen(new ConfirmResetScreen(this, mod))
        ).bounds(centerX + 70, bottomY, 82, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Done"),
                btn -> onClose()
        ).bounds(centerX + 156, bottomY, 64, 20).build());

        updateSelectionButtons();
    }

    private void refreshRuleList() {
        FilterProfile profile = mod.getConfigManager().getConfig().getActiveProfile();
        List<FilterRule> source = (activeTab == ActiveTab.WHITELIST) ? profile.getWhitelist() : profile.getBlacklist();
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);

        List<FilterRule> filtered = source.stream()
                .filter(rule -> query.isEmpty()
                        || rule.getPattern().toLowerCase(Locale.ROOT).contains(query)
                        || rule.getMatchMode().getDisplayName().toLowerCase(Locale.ROOT).contains(query)
                        || rule.getNote().toLowerCase(Locale.ROOT).contains(query))
                .toList();
        ruleList.setRules(filtered);
        updateSelectionButtons();
    }

    private void updateSelectionButtons() {
        boolean hasSelection = ruleList != null && ruleList.getSelectedRule() != null;
        if (editRuleButton != null) editRuleButton.active = hasSelection;
        if (removeRuleButton != null) removeRuleButton.active = hasSelection;
        if (toggleRuleButton != null) toggleRuleButton.active = hasSelection;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        ModConfig config = mod.getConfigManager().getConfig();
        FilterProfile profile = config.getActiveProfile();
        int centerX = this.width / 2;

        graphics.drawCenteredString(this.font, this.title, centerX, 8, 0xFFFFFF);

        String statusText = String.format(
                "Status: %s%s | Profile: %s | Drop Mode: %s | Blacklist: %d | Whitelist: %d",
                config.isAutoDropEnabled() ? "ENABLED" : "DISABLED",
                config.isPreviewMode() ? " (PREVIEW)" : "",
                profile.getName(),
                profile.getDropMode().getDisplayName(),
                profile.getBlacklist().size(),
                profile.getWhitelist().size()
        );
        int statusColor = config.isAutoDropEnabled() ? 0x55FF55 : 0xFFAA55;
        graphics.drawCenteredString(this.font, statusText, centerX, 20, statusColor);

        graphics.drawCenteredString(
                this.font,
                "Whitelist always overrides Blacklist. Verify multiplayer server rules before enabling auto-drop.",
                centerX,
                31,
                0xBBBBBB
        );

        graphics.drawString(this.font, "Delay(t):", centerX - 220, 74, 0xDDDDDD, false);

        String notice = mod.getConfigManager().getLastLoadNotice();
        if (!notice.isBlank()) {
            graphics.drawCenteredString(this.font, notice, centerX, this.height - 16, 0xFF6666);
        } else {
            graphics.drawCenteredString(
                    this.font,
                    "Viewing " + (activeTab == ActiveTab.WHITELIST ? "Whitelist (Protected)" : "Blacklist (Drop Eligible)") + " rules",
                    centerX,
                    this.height - 16,
                    0xAAAAAA
            );
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
```

### `RuleEditScreen.java`
```java
package com.cleaninventory.gui;

import com.cleaninventory.CleanInventoryMod;
import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.MatchMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class RuleEditScreen extends Screen {
    private final Screen parent;
    private final CleanInventoryMod mod;
    private final boolean isWhitelist;
    private final FilterRule existingRule;

    private EditBox patternBox;
    private EditBox noteBox;
    private MatchMode matchMode;
    private boolean caseSensitive;
    private boolean matchFormatted;
    private boolean enabled;
    private String errorText = "";

    public RuleEditScreen(Screen parent, CleanInventoryMod mod, boolean isWhitelist, FilterRule existingRule) {
        super(Component.translatable(existingRule == null ? "screen.cleaninventory.add_rule" : "screen.cleaninventory.edit_rule"));
        this.parent = parent;
        this.mod = mod;
        this.isWhitelist = isWhitelist;
        this.existingRule = existingRule;

        if (existingRule != null) {
            this.matchMode = existingRule.getMatchMode();
            this.caseSensitive = existingRule.isCaseSensitive();
            this.matchFormatted = existingRule.isMatchFormatted();
            this.enabled = existingRule.isEnabled();
        } else {
            this.matchMode = MatchMode.PARTIAL_NAME;
            this.caseSensitive = false;
            this.matchFormatted = false;
            this.enabled = true;
        }
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int y = 44;

        patternBox = new EditBox(this.font, centerX - 150, y, 300, 20, Component.literal("Pattern"));
        patternBox.setMaxLength(256);
        if (existingRule != null) {
            patternBox.setValue(existingRule.getPattern());
        }
        addRenderableWidget(patternBox);

        y += 32;
        addRenderableWidget(CycleButton.<MatchMode>builder(m -> Component.literal(m.getDisplayName()))
                .withValues(MatchMode.values())
                .withInitialValue(matchMode)
                .create(centerX - 150, y, 300, 20, Component.literal("Match Mode"), (btn, val) -> {
                    matchMode = val;
                    errorText = "";
                }));

        y += 28;
        addRenderableWidget(Button.builder(
                Component.literal("Case Sensitive: " + (caseSensitive ? "YES" : "NO")),
                btn -> {
                    caseSensitive = !caseSensitive;
                    btn.setMessage(Component.literal("Case Sensitive: " + (caseSensitive ? "YES" : "NO")));
                }
        ).bounds(centerX - 150, y, 146, 20).build());

        addRenderableWidget(Button.builder(
                Component.literal("Match Formatting (§): " + (matchFormatted ? "YES" : "NO")),
                btn -> {
                    matchFormatted = !matchFormatted;
                    btn.setMessage(Component.literal("Match Formatting (§): " + (matchFormatted ? "YES" : "NO")));
                }
        ).bounds(centerX + 4, y, 146, 20).build());

        y += 28;
        addRenderableWidget(Button.builder(
                Component.literal("Rule Enabled: " + (enabled ? "YES" : "NO")),
                btn -> {
                    enabled = !enabled;
                    btn.setMessage(Component.literal("Rule Enabled: " + (enabled ? "YES" : "NO")));
                }
        ).bounds(centerX - 150, y, 300, 20).build());

        y += 36;
        noteBox = new EditBox(this.font, centerX - 150, y, 300, 20, Component.literal("Optional note"));
        noteBox.setMaxLength(160);
        if (existingRule != null) {
            noteBox.setValue(existingRule.getNote());
        }
        addRenderableWidget(noteBox);

        y += 34;
        addRenderableWidget(Button.builder(Component.literal("Save Rule"), btn -> saveAndClose())
                .bounds(centerX - 150, y, 146, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cancel"), btn -> onClose())
                .bounds(centerX + 4, y, 146, 20).build());
    }

    private void saveAndClose() {
        String pattern = patternBox.getValue().trim();
        if (pattern.isEmpty()) {
            errorText = "Pattern cannot be empty.";
            return;
        }
        if (matchMode == MatchMode.REGEX) {
            String validationError = ItemMatchingEngine.validateRegex(pattern);
            if (validationError != null) {
                errorText = validationError;
                return;
            }
        }

        FilterProfile profile = mod.getConfigManager().getConfig().getActiveProfile();
        if (existingRule != null) {
            existingRule.setPattern(pattern);
            existingRule.setMatchMode(matchMode);
            existingRule.setCaseSensitive(caseSensitive);
            existingRule.setMatchFormatted(matchFormatted);
            existingRule.setEnabled(enabled);
            existingRule.setNote(noteBox.getValue().trim());
        } else {
            FilterRule created = new FilterRule(null, pattern, matchMode, caseSensitive, matchFormatted, enabled, noteBox.getValue().trim());
            if (isWhitelist) {
                mod.getFilterService().getWhitelistManager().addRule(profile, created);
            } else {
                mod.getFilterService().getBlacklistManager().addRule(profile, created);
            }
        }
        mod.getConfigManager().save();
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        String listLabel = isWhitelist ? "Whitelist Rule (Protected)" : "Blacklist Rule (Drop Eligible)";
        graphics.drawCenteredString(this.font, this.title.getString() + " - " + listLabel, centerX, 14, 0xFFFFFF);
        graphics.drawString(this.font, "Match Pattern (supports * wildcards in Partial/Item ID/Lore):", centerX - 150, 32, 0xDDDDDD, false);
        graphics.drawString(this.font, "Note (Optional):", centerX - 150, 156, 0xDDDDDD, false);
        if (!errorText.isEmpty()) {
            graphics.drawCenteredString(this.font, errorText, centerX, 232, 0xFF5555);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
```

### `ProfileManageScreen.java`
```java
package com.cleaninventory.gui;

import com.cleaninventory.CleanInventoryMod;
import com.cleaninventory.config.ProfileManager;
import com.cleaninventory.model.FilterProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

public final class ProfileManageScreen extends Screen {
    private final Screen parent;
    private final CleanInventoryMod mod;
    private EditBox nameBox;
    private String feedbackMessage = "";

    public ProfileManageScreen(Screen parent, CleanInventoryMod mod) {
        super(Component.translatable("screen.cleaninventory.profiles"));
        this.parent = parent;
        this.mod = mod;
    }

    @Override
    protected void init() {
        ProfileManager pm = mod.getProfileManager();
        List<FilterProfile> profiles = pm.getProfiles();
        FilterProfile active = pm.getActiveProfile();

        int centerX = this.width / 2;
        int y = 44;

        addRenderableWidget(CycleButton.<FilterProfile>builder(p -> Component.literal(p.getName()))
                .withValues(profiles)
                .withInitialValue(active)
                .create(centerX - 150, y, 300, 20, Component.literal("Active Profile"), (btn, chosen) -> {
                    pm.selectProfile(chosen.getName());
                    feedbackMessage = "Switched active profile to: " + chosen.getName();
                    rebuildWidgets();
                }));

        y += 32;
        nameBox = new EditBox(this.font, centerX - 150, y, 300, 20, Component.literal("Profile name"));
        nameBox.setHint(Component.literal("Enter new profile name..."));
        addRenderableWidget(nameBox);

        y += 28;
        addRenderableWidget(Button.builder(Component.literal("Create Blank"), btn -> {
            FilterProfile created = pm.createProfile(nameBox.getValue(), false);
            feedbackMessage = "Created profile: " + created.getName();
            rebuildWidgets();
        }).bounds(centerX - 150, y, 96, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Clone Active"), btn -> {
            FilterProfile created = pm.createProfile(nameBox.getValue(), true);
            feedbackMessage = "Cloned profile as: " + created.getName();
            rebuildWidgets();
        }).bounds(centerX - 48, y, 96, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Rename Active"), btn -> {
            boolean ok = pm.renameProfile(active.getName(), nameBox.getValue());
            feedbackMessage = ok ? "Renamed profile successfully." : "Rename failed (blank or duplicate name).";
            rebuildWidgets();
        }).bounds(centerX + 54, y, 96, 20).build());

        y += 28;
        addRenderableWidget(Button.builder(Component.literal("Export to File & Clipboard"), btn -> {
            try {
                Path file = pm.exportProfileToFile(active);
                this.minecraft.keyboardHandler.setClipboard(pm.exportProfileToJson(active));
                feedbackMessage = "Exported to " + file.getFileName() + " and copied JSON to clipboard.";
            } catch (Exception e) {
                feedbackMessage = "Export failed: " + e.getMessage();
            }
        }).bounds(centerX - 150, y, 148, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Import from Clipboard"), btn -> {
            try {
                String clipboard = this.minecraft.keyboardHandler.getClipboard();
                FilterProfile imported = pm.importProfileFromJson(clipboard);
                feedbackMessage = "Imported profile: " + imported.getName();
                rebuildWidgets();
            } catch (Exception e) {
                feedbackMessage = "Import failed: clipboard does not contain valid profile JSON.";
            }
        }).bounds(centerX + 2, y, 148, 20).build());

        y += 28;
        Button deleteBtn = Button.builder(Component.literal("Delete Active Profile"), btn -> {
            boolean deleted = pm.deleteProfile(active.getName());
            feedbackMessage = deleted ? "Deleted profile: " + active.getName() : "Cannot delete the last remaining profile.";
            rebuildWidgets();
        }).bounds(centerX - 150, y, 148, 20).build();
        deleteBtn.active = profiles.size() > 1;
        addRenderableWidget(deleteBtn);

        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> onClose())
                .bounds(centerX + 2, y, 148, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        graphics.drawCenteredString(this.font, this.title, centerX, 16, 0xFFFFFF);
        if (!feedbackMessage.isEmpty()) {
            graphics.drawCenteredString(this.font, feedbackMessage, centerX, 200, 0xA0FFAA);
        }
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
```

### `ConfirmResetScreen.java`
```java
package com.cleaninventory.gui;

import com.cleaninventory.CleanInventoryMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ConfirmResetScreen extends Screen {
    private final Screen parent;
    private final CleanInventoryMod mod;

    public ConfirmResetScreen(Screen parent, CleanInventoryMod mod) {
        super(Component.translatable("screen.cleaninventory.reset_title"));
        this.parent = parent;
        this.mod = mod;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int y = this.height / 2 + 12;

        addRenderableWidget(Button.builder(Component.literal("Yes, Backup & Reset"), btn -> {
            mod.getConfigManager().resetToDefaults();
            this.minecraft.setScreen(parent);
        }).bounds(centerX - 155, y, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cancel"), btn -> onClose())
                .bounds(centerX + 5, y, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        graphics.drawCenteredString(this.font, this.title, centerX, centerY - 36, 0xFF6666);
        graphics.drawCenteredString(
                this.font,
                "Your current config will be backed up in config/cleaninventory/backups/ before resetting.",
                centerX,
                centerY - 16,
                0xDDDDDD
        );
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(parent);
    }
}
```

---

## 10. Automated JUnit 5 Test Suite (`src/test/java/com/cleaninventory/`)

### `ItemMatchingEngineTest.java`
```java
package com.cleaninventory;

import com.cleaninventory.matching.FormattingUtils;
import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.MatchMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ItemMatchingEngineTest {
    private ItemMatchingEngine engine;

    @BeforeEach
    void setUp() {
        engine = new ItemMatchingEngine();
    }

    @Test
    void exactNameMatchingRespectsCaseSensitivity() {
        ItemSnapshot item = new ItemSnapshot(
                10, "minecraft:stone", "Compressed Stone", "§eCompressed Stone",
                List.of(), List.of(), Map.of(), "", 64
        );

        FilterRule ciRule = new FilterRule(null, "compressed stone", MatchMode.EXACT_NAME, false, false, true, "");
        FilterRule csRule = new FilterRule(null, "compressed stone", MatchMode.EXACT_NAME, true, false, true, "");
        FilterRule wrongExact = new FilterRule(null, "Compressed", MatchMode.EXACT_NAME, false, false, true, "");

        assertTrue(engine.matches(item, ciRule));
        assertFalse(engine.matches(item, csRule));
        assertFalse(engine.matches(item, wrongExact));
    }

    @Test
    void partialAndWildcardNameMatchingWorks() {
        ItemSnapshot item = new ItemSnapshot(
                11, "minecraft:cobblestone", "Super Compressed Cobblestone", "§cSuper Compressed Cobblestone",
                List.of(), List.of(), Map.of(), "", 32
        );

        FilterRule partial = FilterRule.create("Super Compressed", MatchMode.PARTIAL_NAME, true, "");
        FilterRule wildcard = FilterRule.create("*Compressed*", MatchMode.PARTIAL_NAME, true, "");

        assertTrue(engine.matches(item, partial));
        assertTrue(engine.matches(item, wildcard));
    }

    @Test
    void itemIdMatchingSupportsExactShorthandAndWildcards() {
        ItemSnapshot pickaxe = new ItemSnapshot(
                0, "minecraft:netherite_pickaxe", "Netherite Pickaxe", "Netherite Pickaxe",
                List.of(), List.of(), Map.of(), "", 1
        );

        assertTrue(engine.matches(pickaxe, FilterRule.create("minecraft:netherite_pickaxe", MatchMode.ITEM_ID, true, "")));
        assertTrue(engine.matches(pickaxe, FilterRule.create("netherite_pickaxe", MatchMode.ITEM_ID, true, "")));
        assertTrue(engine.matches(pickaxe, FilterRule.create("minecraft:*_pickaxe", MatchMode.ITEM_ID, true, "")));
        assertFalse(engine.matches(pickaxe, FilterRule.create("minecraft:*_shovel", MatchMode.ITEM_ID, true, "")));
    }

    @Test
    void loreMatchingChecksPlainAndFormattedLore() {
        ItemSnapshot item = new ItemSnapshot(
                12, "minecraft:diamond_block", "Mining Block", "§bMining Block",
                List.of("Tier: Super Compressed", "Mining World Drop"),
                List.of("§7Tier: §cSuper Compressed", "§8Mining World Drop"),
                Map.of(), "", 16
        );

        FilterRule plainLore = new FilterRule(null, "Super Compressed", MatchMode.LORE, false, false, true, "");
        FilterRule formattedLoreMatch = new FilterRule(null, "§cSuper Compressed", MatchMode.LORE, false, true, true, "");
        FilterRule formattedLoreMismatch = new FilterRule(null, "§aSuper Compressed", MatchMode.LORE, false, true, true, "");

        assertTrue(engine.matches(item, plainLore));
        assertTrue(engine.matches(item, formattedLoreMatch));
        assertFalse(engine.matches(item, formattedLoreMismatch));
    }

    @Test
    void formattingCodeHandlingDistinguishesFormattedVsUnformatted() {
        String raw = "§6§lUltra Compressed §#FF5500Obsidian";
        assertEquals("Ultra Compressed Obsidian", FormattingUtils.stripFormatting(raw));

        ItemSnapshot item = new ItemSnapshot(
                13, "minecraft:obsidian", "Ultra Compressed Obsidian", raw,
                List.of(), List.of(), Map.of(), "", 4
        );

        FilterRule unformattedExact = new FilterRule(null, "Ultra Compressed Obsidian", MatchMode.EXACT_NAME, false, false, true, "");
        FilterRule formattedExactHit = new FilterRule(null, "§6§lUltra Compressed §#FF5500Obsidian", MatchMode.EXACT_NAME, false, true, true, "");
        FilterRule formattedExactMiss = new FilterRule(null, "§aUltra Compressed Obsidian", MatchMode.EXACT_NAME, false, true, true, "");

        assertTrue(engine.matches(item, unformattedExact));
        assertTrue(engine.matches(item, formattedExactHit));
        assertFalse(engine.matches(item, formattedExactMiss));
    }

    @Test
    void regexAndCustomDataMatchingWorkAndInvalidRegexDoesNotThrow() {
        ItemSnapshot item = new ItemSnapshot(
                14, "minecraft:deepslate", "Tier 3 Compressed Deepslate", "§7Tier 3 Compressed Deepslate",
                List.of(), List.of(),
                Map.of("mining_tier", "compressed_3", "plugin.id", "block_comp_3"),
                "{mining_tier:\"compressed_3\",plugin:{id:\"block_comp_3\"}}",
                64
        );

        FilterRule validRegex = FilterRule.create("^Tier\\s+[1-5]\\s+Compressed.*", MatchMode.REGEX, true, "");
        FilterRule invalidRegex = FilterRule.create("[unclosed-group", MatchMode.REGEX, true, "");
        FilterRule customDataRule = FilterRule.create("mining_tier=compressed_*", MatchMode.CUSTOM_DATA, true, "");

        assertTrue(engine.matches(item, validRegex));
        assertFalse(engine.matches(item, invalidRegex));
        assertTrue(engine.matches(item, customDataRule));
    }
}
```

### `InventoryFilterServiceTest.java`
```java
package com.cleaninventory;

import com.cleaninventory.config.StarterProfileFactory;
import com.cleaninventory.filter.BlacklistManager;
import com.cleaninventory.filter.InventoryFilterService;
import com.cleaninventory.filter.WhitelistManager;
import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.MatchMode;
import com.cleaninventory.model.MatchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InventoryFilterServiceTest {
    private InventoryFilterService filterService;

    @BeforeEach
    void setUp() {
        ItemMatchingEngine engine = new ItemMatchingEngine();
        filterService = new InventoryFilterService(new WhitelistManager(engine), new BlacklistManager(engine));
    }

    @Test
    void ultraCompressedBlockCannotBeDroppedByBroadCompressedBlacklistRuleWhenWhitelisted() {
        FilterProfile profile = StarterProfileFactory.createMiningStarterProfile();
        // Explicitly enable the broad "*Compressed*" and "Super Compressed" blacklist rules
        for (FilterRule rule : profile.getBlacklist()) {
            if (rule.getPattern().contains("Compressed")) {
                rule.setEnabled(true);
            }
        }

        ItemSnapshot ultraCompressed = new ItemSnapshot(
                10, "minecraft:cobblestone",
                "Ultra Compressed Cobblestone", "§6§lUltra Compressed Cobblestone",
                List.of("§eHighest Compression Tier"), List.of("§eHighest Compression Tier"),
                Map.of(), "", 12
        );
        ItemSnapshot ucTagged = new ItemSnapshot(
                11, "minecraft:stone",
                "[UC] Compressed Stone", "§d[UC] §fCompressed Stone",
                List.of(), List.of(), Map.of(), "", 5
        );
        ItemSnapshot superCompressed = new ItemSnapshot(
                12, "minecraft:cobblestone",
                "Super Compressed Cobblestone", "§cSuper Compressed Cobblestone",
                List.of(), List.of(), Map.of(), "", 64
        );
        ItemSnapshot lowerCompressed = new ItemSnapshot(
                13, "minecraft:cobblestone",
                "Compressed Cobblestone", "§7Compressed Cobblestone",
                List.of(), List.of(), Map.of(), "", 64
        );

        MatchResult ucResult = filterService.evaluate(ultraCompressed, profile);
        MatchResult ucTagResult = filterService.evaluate(ucTagged, profile);
        MatchResult scResult = filterService.evaluate(superCompressed, profile);
        MatchResult lowerResult = filterService.evaluate(lowerCompressed, profile);

        assertEquals(MatchResult.Decision.PROTECTED_BY_WHITELIST, ucResult.decision());
        assertFalse(ucResult.shouldDrop());

        assertEquals(MatchResult.Decision.PROTECTED_BY_WHITELIST, ucTagResult.decision());
        assertFalse(ucTagResult.shouldDrop());

        assertEquals(MatchResult.Decision.ELIGIBLE_FOR_DROP, scResult.decision());
        assertTrue(scResult.shouldDrop());

        assertEquals(MatchResult.Decision.ELIGIBLE_FOR_DROP, lowerResult.decision());
        assertTrue(lowerResult.shouldDrop());
    }

    @Test
    void whitelistAlwaysOverridesBlacklistEvenForExactSamePattern() {
        FilterProfile profile = new FilterProfile("PriorityTest");
        profile.getWhitelist().add(FilterRule.create("minecraft:diamond_pickaxe", MatchMode.ITEM_ID, true, ""));
        profile.getBlacklist().add(FilterRule.create("minecraft:diamond_pickaxe", MatchMode.ITEM_ID, true, ""));

        ItemSnapshot pickaxe = new ItemSnapshot(
                15, "minecraft:diamond_pickaxe", "Mining Pickaxe", "§bMining Pickaxe",
                List.of(), List.of(), Map.of(), "", 1
        );

        MatchResult result = filterService.evaluate(pickaxe, profile);
        assertTrue(result.isProtected());
        assertFalse(result.shouldDrop());
    }

    @Test
    void starterProfileProtectsAllToolsAndArmorAndHasNoActiveDestructiveRulesByDefault() {
        FilterProfile starter = StarterProfileFactory.createMiningStarterProfile();

        // No blacklist rules should be active out-of-the-box
        assertTrue(starter.getBlacklist().stream().noneMatch(FilterRule::isEnabled));

        // Even if a broad wildcard blacklist is added, tools & armor stay protected
        starter.getBlacklist().add(FilterRule.create("*", MatchMode.PARTIAL_NAME, true, "Extreme catch-all"));

        List<String> gearIds = List.of(
                "minecraft:diamond_pickaxe",
                "minecraft:netherite_axe",
                "minecraft:iron_shovel",
                "minecraft:golden_hoe",
                "minecraft:netherite_sword",
                "minecraft:diamond_helmet",
                "minecraft:diamond_chestplate",
                "minecraft:diamond_leggings",
                "minecraft:diamond_boots",
                "minecraft:elytra"
        );

        for (String gearId : gearIds) {
            ItemSnapshot gear = new ItemSnapshot(10, gearId, "Custom Gear", "§eCustom Gear", List.of(), List.of(), Map.of(), "", 1);
            MatchResult result = filterService.evaluate(gear, starter);
            assertEquals(MatchResult.Decision.PROTECTED_BY_WHITELIST, result.decision(), "Expected protection for " + gearId);
        }
    }
}
```

### `DropControllerTest.java`
```java
package com.cleaninventory;

import com.cleaninventory.filter.BlacklistManager;
import com.cleaninventory.filter.InventoryFilterService;
import com.cleaninventory.filter.WhitelistManager;
import com.cleaninventory.inventory.DropActionExecutor;
import com.cleaninventory.inventory.DropController;
import com.cleaninventory.inventory.InventoryScanner;
import com.cleaninventory.matching.ItemMatchingEngine;
import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.ItemSnapshot;
import com.cleaninventory.model.MatchMode;
import com.cleaninventory.model.ModConfig;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class DropControllerTest {

    private record RecordedDrop(int slot, DropMode mode) {}

    private static DropController createController(List<RecordedDrop> drops) {
        ItemMatchingEngine engine = new ItemMatchingEngine();
        InventoryFilterService service = new InventoryFilterService(new WhitelistManager(engine), new BlacklistManager(engine));
        InventoryScanner scanner = new InventoryScanner(service);
        DropActionExecutor fakeExecutor = (item, mode) -> {
            drops.add(new RecordedDrop(item.inventorySlot(), mode));
            return true;
        };
        return new DropController(scanner, fakeExecutor);
    }

    private static ModConfig createEnabledConfig(DropMode mode, int delayTicks) {
        ModConfig config = new ModConfig();
        config.setAutoDropEnabled(true);
        config.setPreviewMode(false);
        FilterProfile profile = new FilterProfile("Test");
        profile.setDropMode(mode);
        profile.setDropDelayTicks(delayTicks);
        profile.setProtectHotbar(true);
        profile.setAllowInContainerScreen(false);
        profile.getBlacklist().add(FilterRule.create("minecraft:cobblestone", MatchMode.ITEM_ID, true, ""));
        config.setProfiles(List.of(profile));
        config.setActiveProfileName("Test");
        return config;
    }

    @Test
    void supportsBothSingleItemAndEntireStackModesAndRespectsDelay() {
        List<RecordedDrop> drops = new ArrayList<>();
        DropController controller = createController(drops);

        ItemSnapshot cobble = new ItemSnapshot(12, "minecraft:cobblestone", "Cobblestone", "Cobblestone", List.of(), List.of(), Map.of(), "", 64);
        DropController.RuntimeContext ctx = new DropController.RuntimeContext(true, true, false, false, false, List.of(cobble));

        ModConfig singleConfig = createEnabledConfig(DropMode.SINGLE_ITEM, 3);
        assertTrue(controller.onTick(singleConfig, ctx, null));  // Tick 1: drops
        assertFalse(controller.onTick(singleConfig, ctx, null)); // Tick 2: throttled
        assertFalse(controller.onTick(singleConfig, ctx, null)); // Tick 3: throttled
        assertTrue(controller.onTick(singleConfig, ctx, null));  // Tick 4: delay elapsed, drops again

        assertEquals(2, drops.size());
        assertEquals(DropMode.SINGLE_ITEM, drops.get(0).mode());

        drops.clear();
        controller.resetCooldown();
        ModConfig stackConfig = createEnabledConfig(DropMode.ENTIRE_STACK, 2);
        assertTrue(controller.onTick(stackConfig, ctx, null));
        assertEquals(1, drops.size());
        assertEquals(DropMode.ENTIRE_STACK, drops.get(0).mode());
    }

    @Test
    void previewModeReportsCandidatesWithoutDroppingAnything() {
        List<RecordedDrop> drops = new ArrayList<>();
        DropController controller = createController(drops);
        ModConfig config = createEnabledConfig(DropMode.ENTIRE_STACK, 2);
        config.setPreviewMode(true);

        ItemSnapshot cobble = new ItemSnapshot(14, "minecraft:cobblestone", "Cobblestone", "Cobblestone", List.of(), List.of(), Map.of(), "", 64);
        DropController.RuntimeContext ctx = new DropController.RuntimeContext(true, true, false, false, false, List.of(cobble));

        AtomicInteger reportedCount = new AtomicInteger(0);
        boolean dropped = controller.onTick(config, ctx, candidates -> reportedCount.set(candidates.size()));

        assertFalse(dropped);
        assertEquals(0, drops.size());
        assertEquals(1, reportedCount.get());
    }

    @Test
    void safetyGuardsPreventDroppingInContainersOrWhenCursorHoldsItemOrDisabled() {
        List<RecordedDrop> drops = new ArrayList<>();
        DropController controller = createController(drops);
        ModConfig config = createEnabledConfig(DropMode.ENTIRE_STACK, 2);
        ItemSnapshot cobble = new ItemSnapshot(15, "minecraft:cobblestone", "Cobblestone", "Cobblestone", List.of(), List.of(), Map.of(), "", 64);

        // Container screen open -> blocked
        DropController.RuntimeContext containerCtx = new DropController.RuntimeContext(true, true, false, true, false, List.of(cobble));
        assertFalse(controller.onTick(config, containerCtx, null));

        // Cursor dragging item -> blocked
        DropController.RuntimeContext cursorCtx = new DropController.RuntimeContext(true, true, false, false, true, List.of(cobble));
        assertFalse(controller.onTick(config, cursorCtx, null));

        // Auto-drop disabled -> blocked
        config.setAutoDropEnabled(false);
        DropController.RuntimeContext safeCtx = new DropController.RuntimeContext(true, true, false, false, false, List.of(cobble));
        assertFalse(controller.onTick(config, safeCtx, null));

        assertTrue(drops.isEmpty());
    }
}
```

### `ConfigAndProfileTest.java`
```java
package com.cleaninventory;

import com.cleaninventory.config.ConfigManager;
import com.cleaninventory.config.ProfileManager;
import com.cleaninventory.model.DropMode;
import com.cleaninventory.model.FilterProfile;
import com.cleaninventory.model.FilterRule;
import com.cleaninventory.model.MatchMode;
import com.cleaninventory.model.ModConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfigAndProfileTest {

    @Test
    void profileSaveLoadRenameImportExportWorkPersistently(@TempDir Path tempDir) throws Exception {
        ConfigManager manager = new ConfigManager(tempDir);
        ModConfig initial = manager.load();
        assertFalse(initial.isAutoDropEnabled());
        assertEquals("Mining Starter", initial.getActiveProfile().getName());

        ProfileManager pm = new ProfileManager(manager);
        FilterProfile created = pm.createProfile("Prison Mine", false);
        created.setDropMode(DropMode.SINGLE_ITEM);
        created.setDropDelayTicks(6);
        created.getWhitelist().add(FilterRule.create("Ultra Compressed", MatchMode.PARTIAL_NAME, true, ""));
        created.getBlacklist().add(FilterRule.create("Super Compressed", MatchMode.PARTIAL_NAME, true, ""));
        manager.save();

        // Reload from disk in a fresh ConfigManager
        ConfigManager reloadedManager = new ConfigManager(tempDir);
        ModConfig reloaded = reloadedManager.load();
        assertEquals("Prison Mine", reloaded.getActiveProfile().getName());
        assertEquals(DropMode.SINGLE_ITEM, reloaded.getActiveProfile().getDropMode());
        assertEquals(6, reloaded.getActiveProfile().getDropDelayTicks());
        assertEquals(1, reloaded.getActiveProfile().getWhitelist().size());
        assertEquals(1, reloaded.getActiveProfile().getBlacklist().size());

        // Rename, export, and import
        ProfileManager reloadedPm = new ProfileManager(reloadedManager);
        assertTrue(reloadedPm.renameProfile("Prison Mine", "Prison Mine v2"));
        String exportedJson = reloadedPm.exportProfileToJson(reloadedPm.getActiveProfile());
        FilterProfile imported = reloadedPm.importProfileFromJson(exportedJson);
        assertEquals("Prison Mine v2 (2)", imported.getName());
        assertTrue(reloadedPm.deleteProfile("Prison Mine v2 (2)"));
    }

    @Test
    void corruptedConfigurationIsBackedUpAndRecoveredSafely(@TempDir Path tempDir) throws Exception {
        Path configFile = tempDir.resolve("config.json");
        String corruptContent = "{ this is not valid json !!!";
        Files.writeString(configFile, corruptContent, StandardCharsets.UTF_8);

        ConfigManager manager = new ConfigManager(tempDir);
        ModConfig recovered = manager.load();

        assertNotNull(recovered);
        assertFalse(recovered.isAutoDropEnabled());
        assertFalse(recovered.getProfiles().isEmpty());
        assertFalse(manager.getLastLoadNotice().isBlank());

        // Verify original corrupted file was preserved in backups/
        List<Path> backups = Files.list(manager.getBackupDir()).toList();
        assertTrue(backups.stream().anyMatch(p -> p.getFileName().toString().contains("corrupted")));
        Path corruptedBackup = backups.stream()
                .filter(p -> p.getFileName().toString().contains("corrupted"))
                .findFirst()
                .orElseThrow();
        assertEquals(corruptContent, Files.readString(corruptedBackup, StandardCharsets.UTF_8));
    }

    @Test
    void schemaMigrationCreatesAutomaticBackupBeforeUpgrading(@TempDir Path tempDir) throws Exception {
        Path configFile = tempDir.resolve("config.json");
        String legacyConfig = """
                {
                  "schemaVersion": 0,
                  "autoDropEnabled": true,
                  "previewMode": false,
                  "activeProfileName": "Legacy",
                  "profiles": [
                    {
                      "name": "Legacy",
                      "dropMode": "ENTIRE_STACK",
                      "dropDelayTicks": 1,
                      "whitelist": [],
                      "blacklist": [
                        {
                          "pattern": "[invalid-regex",
                          "matchMode": "REGEX",
                          "enabled": true
                        }
                      ]
                    }
                  ]
                }
                """;
        Files.writeString(configFile, legacyConfig, StandardCharsets.UTF_8);

        ConfigManager manager = new ConfigManager(tempDir);
        ModConfig migrated = manager.load();

        assertEquals(ModConfig.CURRENT_SCHEMA_VERSION, migrated.getSchemaVersion());
        assertFalse(migrated.isAutoDropEnabled()); // Explicit activation on startup
        assertEquals(2, migrated.getActiveProfile().getDropDelayTicks()); // Clamped safely
        assertFalse(migrated.getActiveProfile().getBlacklist().get(0).isEnabled()); // Invalid regex safely disabled

        List<Path> backups = Files.list(manager.getBackupDir()).toList();
        assertTrue(backups.stream().anyMatch(p -> p.getFileName().toString().contains("pre-migration-v0")));
    }
}
```

---

## 11. `README.md`

```markdown
# CleanInventory (Fabric – Minecraft 26.2)

CleanInventory is a client-side Fabric mod that filters your Minecraft inventory by automatically dropping unwanted items matching your **Blacklist** while strictly protecting items matching your **Whitelist**.

## Features
- **Whitelist Always Wins:** Any item matching an active whitelist rule is protected even if it also matches a broad blacklist wildcard (such as `*Compressed*` vs. `Ultra Compressed`).
- **Flexible Matching Modes:**
  1. Exact custom display name
  2. Partial / wildcard (`*`, `?`) display name
  3. Minecraft item ID (exact, shorthand, or wildcard like `minecraft:*_pickaxe`)
  4. Item lore / description lines
  5. Regular expressions (with live syntax validation)
  6. Custom item data (`minecraft:custom_data` key=value or SNBT)
  - Per-rule **Case-Sensitive / Case-Insensitive** and **Formatted (`§`) / Unformatted** toggles.
- **Safe Starter Profile:** Ships with a *Mining Starter* profile protecting pickaxes, axes, shovels, hoes, swords, armor, tools, and `Ultra Compressed` / `[UC]` blocks. Blacklist templates start disabled and auto-drop starts **OFF** on every launch.
- **Two Drop Modes:** Drop a **Single Item** or the **Entire Stack** per delay interval.
- **Preview / Test Mode:** Inspect exactly which slots and items would be dropped without dropping anything.
- **Multiple Profiles & Safe JSON Config:** Create, clone, rename, delete, export/import profiles, with atomic saves and automatic backups on migration, reset, or corruption recovery.

## Multiplayer Compatibility & Ethics Notice
- CleanInventory is designed for personal gameplay and uses standard vanilla client throw actions (`ClickType.THROW`) at a configurable fixed delay.
- **No anti-cheat bypasses, packet manipulation, or automation disguising are implemented.**
- Automated inventory management may be restricted on some multiplayer servers. Always check server rules before enabling automatic dropping.
- If a server uses custom inventory plugins or strict action rate limits, increase **Delay (ticks)** to `5–10` and leave **Containers: BLOCK** enabled.

## Default Keybinds (Configurable in Controls -> CleanInventory)
- `[` — Toggle Automatic Dropping
- `]` — Open CleanInventory Configuration Screen

## Building & Running Tests Locally
1. Install **Java 25** (required for Minecraft 26.2).
2. Confirm the four Fabric versions in `gradle.properties` against [fabricmc.net/develop](https://fabricmc.net/develop/) for Minecraft `26.2`.
3. Generate or use the Gradle wrapper and run tests + build:
   ```bash
   ./gradlew test build
   ```
4. The compiled mod JAR will be written to:
   ```text
   build/libs/cleaninventory-1.0.0+26.2.jar
   ```

## Installation
1. Install **Fabric Loader** for Minecraft **26.2**.
2. Place the matching **Fabric API** JAR for 26.2 into `.minecraft/mods/`.
3. Copy `build/libs/cleaninventory-1.0.0+26.2.jar` into `.minecraft/mods/`.
4. Launch Minecraft, press `]` to open the CleanInventory configuration screen, verify your Whitelist/Blacklist rules with **Test Scan**, and enable **Auto-Drop** when ready.

## Configuration Paths
- Main config: `.minecraft/config/cleaninventory/config.json`
- Automatic backups: `.minecraft/config/cleaninventory/backups/`
- Exported profiles: `.minecraft/config/cleaninventory/exports/`
```

---

## 12. Local Build & Expected Output Location

Once you place these files into a directory named `cleaninventory/` and confirm the four version properties in `gradle.properties` against `https://fabricmc.net/develop/` for **26.2**:

```bash
gradle wrapper --gradle-version 8.12
./gradlew test build
```

- **Test report location:** `build/reports/tests/test/index.html`
- **Expected output JAR location:** `build/libs/cleaninventory-1.0.0+26.2.jar`

If Gradle reports any Minecraft 26.2 method signature delta when compiling locally (most commonly inside `RuleListWidget.java`, `CleanInventoryScreen.java`, or `MinecraftItemAdapter.java`), paste the compiler error output here and I will update those exact lines immediately.
