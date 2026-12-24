<!--
SPDX-FileCopyrightText: 2026 Anthony Accioly

SPDX-License-Identifier: Apache-2.0
-->

# Group By Annotation

<img src="src/main/resources/META-INF/pluginIcon.svg" width="96" height="96" alt="Group By Annotation logo" align="right"/>

A simple IntelliJ IDEA plugin that adds an **Annotations** grouper to the Structure View for Java and Kotlin.

## Demo

<video src="docs/how-to-use.mov" controls width="720">
  Your browser does not support the video tag.
</video>

[Open the how-to-use video](docs/how-to-use.mov)

## What it does

- Groups methods, fields, properties, and Kotlin constructor properties by their annotations.
- A member with multiple annotations appears under each annotation group.
- Members without a considered annotation stay ungrouped under their class, file, or supertype group.
- Works alongside the Java Structure View's existing groupers:
  - **Methods by Defining Type** (supertype grouping) stays first, with annotation groups nested inside supertype groups.
  - **Properties** grouping continues to work inside annotation groups.
- Settings live under **Settings | Tools | Group by Annotation**:
  - Group by all annotations except the listed ones, or only by the listed ones.
  - Patterns can be short names, fully qualified names, or use `*` and `?` wildcards.
  - Optionally exclude default JDK and Kotlin annotations (`@Override`, `@Deprecated`, `@JvmStatic`, ...).

## How to use

1. Open the Structure View for a Java or Kotlin file.
2. Open the **Group By** menu in the Structure View toolbar.
3. Enable **Annotations**. You can combine it with **Methods by Defining Type** and **Show Properties**.

The annotations configuration page is under **Settings | Tools | Group by Annotation**.

![Group by Annotation configuration](docs/configuration.png)

## Development

Requires JDK 17.

```shell
./gradlew test          # Run plugin tests
./gradlew runIde        # Run a sandbox IDE with the plugin
./gradlew verifyPlugin  # Verify plugin compatibility
```

## License

This project is licensed under the Apache License 2.0. See [`LICENSE`](LICENSE).
