/*
 * Copyright (c) 2020. Toast Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.dsl.RepositoryHandler
import org.gradle.api.artifacts.transform.InputArtifact
import org.gradle.api.artifacts.transform.TransformAction
import org.gradle.api.artifacts.transform.TransformOutputs
import org.gradle.api.artifacts.transform.TransformParameters
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.FileSystemLocation
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.registerTransform
import java.util.zip.ZipFile

const val SDK_GROUP = "com.google.android.sdk"

/**
 * The SDK that core library desugaring is evaluated against, i.e. what an app would use as its
 * compileSdk. Keep this at the newest SDK that the R8 version in use supports.
 */
private const val DESUGARING_COMPILE_SDK = "platform-37.0:r01"

/**
 * The first SDK that ships `optional/org.apache.http.legacy.jar`. Earlier SDKs still have
 * the Apache HTTP client in `android.jar`.
 */
const val HTTP_LEGACY_MIN_API = 23

/**
 * The first API level where `org.apache.http.legacy` is no longer on the boot classpath
 * and is only loaded for applications that request it with `<uses-library>`.
 */
const val HTTP_LEGACY_OPTIONAL_API = 28

private const val HTTP_LEGACY_FALLBACK_SDK = "platform-23:r03"

private const val ANDROID_JAR = "android.jar"
private const val HTTP_LEGACY_JAR = "optional/org.apache.http.legacy.jar"
private val ARTIFACT_TYPE_ATTRIBUTE = Attribute.of("artifactType", String::class.java)
private val UNPACKED_SDK_ATTRIBUTE = Attribute.of("unpackedSdk", Boolean::class.javaObjectType)
private val UNPACKED_HTTP_LEGACY_ATTRIBUTE = Attribute.of("unpackedHttpLegacy", Boolean::class.javaObjectType)

/**
 * This [artifact transform](https://docs.gradle.org/current/userguide/artifact_transforms.html)
 * extracts a single jar, e.g. android.jar, from the Android SDK Platform zip archive.
 */
abstract class ExtractSdkTransform : TransformAction<ExtractSdkTransform.Parameters> {
    interface Parameters : TransformParameters {
        /**
         * The path of the jar relative to the root directory of the archive.
         */
        @get:Input
        val jar: Property<String>
    }

    @get:InputArtifact
    abstract val inputArtifact: Provider<FileSystemLocation>

    override fun transform(outputs: TransformOutputs) {
        val jar = parameters.jar.get()

        ZipFile(inputArtifact.get().asFile).use { sdkArchive ->
            // every entry is under a single root directory, e.g. android-6.0/android.jar
            val entry =
                sdkArchive.entries().asSequence().find { it.name.substringAfter('/') == jar }
                    ?: throw IllegalArgumentException("${inputArtifact.get().asFile.name} does not contain $jar")

            sdkArchive.getInputStream(entry).use { i ->
                outputs.file(jar.substringAfterLast('/')).outputStream().use { o ->
                    i.copyTo(o)
                }
            }
        }
    }
}

fun Project.extractSdk() {
    configurations.named(Configurations.ANDROID_SDK) {
        attributes.attribute(UNPACKED_SDK_ATTRIBUTE, true)
    }

    dependencies {
        attributesSchema {
            attribute(UNPACKED_SDK_ATTRIBUTE)
        }

        attributesSchema {
            attribute(UNPACKED_HTTP_LEGACY_ATTRIBUTE)
        }

        artifactTypes.create("zip") {
            attributes.attribute(UNPACKED_SDK_ATTRIBUTE, false)
            attributes.attribute(UNPACKED_HTTP_LEGACY_ATTRIBUTE, false)
        }

        registerTransform(ExtractSdkTransform::class) {
            from.attribute(UNPACKED_SDK_ATTRIBUTE, false).attribute(ARTIFACT_TYPE_ATTRIBUTE, "zip")
            to.attribute(UNPACKED_SDK_ATTRIBUTE, true).attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar")
            parameters.jar.set(ANDROID_JAR)
        }

        registerTransform(ExtractSdkTransform::class) {
            from.attribute(UNPACKED_HTTP_LEGACY_ATTRIBUTE, false).attribute(ARTIFACT_TYPE_ATTRIBUTE, "zip")
            to.attribute(UNPACKED_HTTP_LEGACY_ATTRIBUTE, true).attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar")
            parameters.jar.set(HTTP_LEGACY_JAR)
        }
    }
}

/**
 * Creates the configuration that resolves to `org.apache.http.legacy.jar` of the SDK of this project.
 *
 * SDKs below [HTTP_LEGACY_MIN_API] do not ship the jar, so the one from API [HTTP_LEGACY_MIN_API] is used instead.
 * Only its `org.apache.commons` classes, which did not change between these API levels, are taken from it.
 */
fun Project.httpLegacyLibrary(apiLevel: Int): Configuration {
    val sdk = configurations.getByName(Configurations.ANDROID_SDK)

    return configurations.create(Configurations.HTTP_LEGACY) {
        attributes.attribute(UNPACKED_HTTP_LEGACY_ATTRIBUTE, true)

        if (apiLevel >= HTTP_LEGACY_MIN_API) {
            extendsFrom(sdk)
        } else {
            this@httpLegacyLibrary.dependencies.add(name, "$SDK_GROUP:$HTTP_LEGACY_FALLBACK_SDK@zip")
        }
    }
}


/**
 * Enables Gradle to download artifacts from the Android SDK (non-Maven) repository.
 */
fun RepositoryHandler.androidSdk() {
    ivy {
        setUrl("https://dl.google.com/android/repository")

        content {
            includeGroup(SDK_GROUP)
        }

        patternLayout {
            artifact("/[module]_[revision].[ext]")
        }

        metadataSources {
            artifact()
        }
    }
}

fun Project.sdk(sdk: String) {
    dependencies {
        add(Configurations.ANDROID_SDK, "$SDK_GROUP:$sdk@zip")
    }
}

/**
 * Creates the configuration that resolves to the `android.jar` of [DESUGARING_COMPILE_SDK].
 * Requires [extractSdk] to have been applied to the project.
 */
fun Project.desugaringCompileSdk(): Configuration {
    val configuration = configurations.create(Configurations.DESUGARING_COMPILE_SDK) {
        attributes.attribute(UNPACKED_SDK_ATTRIBUTE, true)
    }

    dependencies.add(configuration.name, "$SDK_GROUP:$DESUGARING_COMPILE_SDK@zip")

    return configuration
}
