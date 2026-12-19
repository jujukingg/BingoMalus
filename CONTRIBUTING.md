# Contributing to BingoMalus

Thank you for your interest in contributing to **BingoMalus**!

## Prerequisites

- **JDK 8 (64-bit)** for compiling and running Minecraft 1.16.5 (Java 8 bytecode target)
- **JDK 17** for running Gradle 8.4 (automatically uses JDK 8 toolchain via `java.toolchain.languageVersion = 8`)
- **Minecraft Forge 1.16.5 (36.2.42)** via ForgeGradle (downloaded automatically on first build)

## Building Locally

```bash
# Linux / macOS
./gradlew build -x test

# Windows
.\gradlew.bat build -x test
```

The compiled, reobfuscated mod JAR is output to:
```text
build/libs/bingomalus-forge-1.16.5-<version>.jar
```

## Running in Development

```bash
# Start a local dedicated server
./gradlew runServer

# Start a local client (custom username & isolated run directory)
./gradlew -Pmc_user=DevPlayer1 -Pmc_dir=client1 runClient
```

## Code Standards

1. **Java 8 compatibility strictly enforced**: do not use Java 9+ APIs or syntax (e.g., `var`, `List.of`, `Map.of`, switch expressions).
2. **Strict Client / Dedicated Server isolation**:
   - Never import `net.minecraft.client.*` or `org.lwjgl.*` outside `com.bingomalus.client.*`.
   - Never call `@OnlyIn(Dist.CLIENT)` methods (such as `Item.getDescription()`, `Block.getName()`, or `I18n.get()`) from common/server code; use `TranslationTextComponent` and `getDescriptionId()` instead.
3. **Localization**: add any new user-facing string to both `src/main/resources/assets/bingomalus/lang/en_us.json` and `fr_fr.json`.
4. **Verify before opening a PR**: run `./gradlew build -x test` and confirm the reobfuscated JAR compiles cleanly.
