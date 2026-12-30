# Gummy Bears

[![Github Actions](https://github.com/open-toast/gummy-bears/actions/workflows/ci.yml/badge.svg)](https://github.com/open-toast/gummy-bears/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/com.toasttab.android/gummy-bears-api-24)](https://search.maven.org/artifact/com.toasttab.android/gummy-bears-api-24)

_Some sugar for all of your animal sniffing needs_.

This project ships [Animal Sniffer](https://github.com/mojohaus/animal-sniffer) and [Expediter](https://github.com/open-toast/expediter) signatures that account for desugared APIs for Android 4.4 and above (API level 19+). Read the [Background](#background) section below if none of this makes sense.

## Background

Imagine you are maintaining an Android app supporting devices with API level 21 and above. Your app probably uses a bunch of third-party, general-purpose Java libraries (think serialization, http clients, etc.). One day, one of those libraries decides to start using `java.time` on a code path that your app exercises. You (or dependabot) pull the new version of the library into the app, run the app on an API 21 device → `java.time` requires API 26 → **boom**, now you have a crash.

These types of binary incompatibility errors can be costly, so people have built tools to do some sort of static link checking at build time to prevent them.

### Animal Sniffer

[Animal Sniffer](https://www.mojohaus.org/animal-sniffer/) checks your project's ABI compatibility against a java library. Originally built to check compatibility against the JDK itself, it is now most commonly used to assert basic compatibility with Android.

Animal Sniffer works by (a) snapshotting a library into reusable, serialized set of class, method, and field signatures and (b) introspecting project's bytecode and matching it against those signatures.

### Expediter

[Expediter](https://github.com/open-toast/expediter) is a more complete Java bytecode compatibility tool: it can cross-check dependencies against each other, detect additional flavors of incompatibility beyond missing members, etc. But its workflow is similar: (a) snapshot an API surface and (b) check code against the snapshot.

### Android

Naively, one could extract android.jar from the particular version of Android SDK and snapshot it into a set of signatures.

But that would not be correct and would likely not work if you use Kotlin. Let's look at [Integer.hashCode(int)](https://developer.android.com/reference/java/lang/Integer#hashCode(int)). Per documentation, it was `Added in API level 24`. And indeed, it is only present in android.jar for API levels 24+. 

And yet, if you have a Kotlin `data class` with an `Int` field, the Kotlin compiler will generate calls to `Integer.hashCode(int)`, and it will run perfectly fine on an API 21 (or even an API 19) device.

But how? When the APK is assembled, the D8/R8 toolchain transforms java bytecode into Android (Dalvik/Art) bytecode. As part of that transformation, it rewrites (or _desugars_ or _backports_) some instructions and API calls that are not natively supported by the Android SDK and VM. In our example, `Integer.hashCode(int)` effectively gets inlined. Calls to methods like `List.of` are redirected to synthetic classes, lambdas are desugared into synthetic classes, [indy string concatenation](https://openjdk.org/jeps/280) is rewritten to use `StringBuilder`, etc.

[Core library desugaring](https://developer.android.com/studio/write/java8-support-table) goes even further and backports larger sets of APIs, like `java.time`, to older devices.

[This article](https://jakewharton.com/d8-library-desugaring/) explains desugaring in more detail.

### Gummy Bears

This project provides a safe and reasonably accurate set of Animal Sniffer and Expediter signatures for Android 4.4-17 (API 19-37). The signatures universally desugared by D8/R8 are generated from hand-written stubs.

Gummy Bears signatures are used by [Jackson](https://github.com/fasterxml/jackson), [Guava](https://github.com/google/guava), [Truth](https://github.com/google/truth), and other popular libraries.

### Core library desugaring

This project also provides signatures for APIs available via [core library desugaring](https://developer.android.com/studio/write/java8-support), including `java.time`, `ConcurrentHashMap`, etc.

Each `desugar_jdk_libs` 2.x flavor has its own signature.
These signatures require version 2.1.5 or later:

| Flavor | Classifier |
| --- | --- |
| [Minimal](https://developer.android.com/studio/write/java11-minimal-support-table) | `coreLib2Minimal` |
| [Default](https://developer.android.com/studio/write/java11-default-support-table) | `coreLib2` |
| [NIO](https://developer.android.com/studio/write/java11-nio-support-table) | `coreLib2Nio` |

Using signatures with core library desugaring to validate a library effectively implies that all Android projects consuming the library
must have core library desugaring enabled at build time and bring in the appropriate version of `desugar_jdk_libs`.

### Built-in libraries

Android ships a few third-party libraries of its own. They are loaded before the classes of the application, so the copy bundled
with the application is never used, and they are much older than what an application is likely to bundle. The classic example is
`org.apache.commons.codec.binary.Hex.encodeHexString`, which fails with `NoSuchMethodError` because the framework's version
of commons-codec does not have it.

Some of these libraries, like `org.json`, are public APIs and are a part of the regular signatures. The rest is published
as separate type descriptors in the Expediter format.

| Classifier | API levels | Contents |
| --- | --- | --- |
| `hidden` | 19-22 | `org.apache.commons.codec` and `org.apache.commons.logging`, which are on the boot classpath but are missing from `android.jar` |
| `hidden` | 23-27 | same, plus the Apache HTTP client, `org.apache.http`, which was removed from `android.jar` in API 23 but stayed on the boot classpath |
| `httpLegacy` | 28+ | the `org.apache.http.legacy` library, which is no longer on the boot classpath and is only loaded for applications that request it with `<uses-library>` |

The `hidden` classes are not APIs. They are gone from the boot classpath in API 28, so an application cannot rely on them, but, where
they are present, they take precedence over the application's own classes with the same names.

## How to use with Animal Sniffer

Specify the latest version `com.toasttab.android:gummy-bears-api-${api}` as the set of signatures for Animal Sniffer.

### Gradle

```kotlin
plugins {
    id("ru.vyarus.animalsniffer") version "2.0.1"
}

dependencies {
    add("signature", "com.toasttab.android:gummy-bears-api-24:0.17.0@signature")
}
```

With the default flavor of core library desugaring:

```kotlin
dependencies {
    add("signature", "com.toasttab.android:gummy-bears-api-24:0.17.0:coreLib2@signature")
}
```

### Maven

```xml
<plugin>
    <groupId>org.codehaus.mojo</groupId>
    <artifactId>animal-sniffer-maven-plugin</artifactId>
    <version>1.30.0</version>
    <configuration>
        <signature>
            <groupId>com.toasttab.android</groupId>
            <artifactId>gummy-bears-api-21</artifactId>
            <version>0.17.0</version>
        </signature>
    </configuration>
</plugin>
```

## Expediter

Expediter ships a Gradle plugin with built-in support for Android compatibility checks (using Gummy Bears signatures) in its DSL. See https://github.com/open-toast/expediter#serialized-type-descriptors. 

## License

This project is licensed under the Apache 2 License - see the [LICENSE](LICENSE) file for details.
