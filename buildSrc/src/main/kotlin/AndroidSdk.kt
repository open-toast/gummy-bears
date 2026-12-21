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
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.registerTransform
import java.util.zip.ZipFile

const val SDK_GROUP = "com.google.android.sdk"

/**
 * The SDK that core library desugaring is evaluated against, i.e. what an app would use as its
 * compileSdk. Keep this at the newest SDK that the R8 version in use supports.
 */
private const val DESUGARING_COMPILE_SDK = "platform-37.0:r01"

private const val ANDROID_JAR = "android.jar"
private val ARTIFACT_TYPE_ATTRIBUTE = Attribute.of("artifactType", String::class.java)
private val UNPACKED_SDK_ATTRIBUTE = Attribute.of("unpackedSdk", Boolean::class.javaObjectType)

/**
 * This [artifact transform](https://docs.gradle.org/current/userguide/artifact_transforms.html)
 * extracts android.jar from the Android SDK Platform zip archive.
 */
abstract class ExtractSdkTransform : TransformAction<TransformParameters.None> {
    @get:InputArtifact
    abstract val inputArtifact: Provider<FileSystemLocation>

    override fun transform(outputs: TransformOutputs) {
        val sdkArchive = ZipFile(inputArtifact.get().asFile)

        val androidJarEntry = sdkArchive.entries().asSequence().find { it.name.endsWith(ANDROID_JAR) }

        sdkArchive.getInputStream(androidJarEntry).use { i ->
            outputs.file(ANDROID_JAR).outputStream().use { o ->
                i.copyTo(o)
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

        artifactTypes.create("zip") {
            attributes.attribute(UNPACKED_SDK_ATTRIBUTE, false)
        }

        registerTransform(ExtractSdkTransform::class) {
            from.attribute(UNPACKED_SDK_ATTRIBUTE, false).attribute(ARTIFACT_TYPE_ATTRIBUTE, "zip")
            to.attribute(UNPACKED_SDK_ATTRIBUTE, true).attribute(ARTIFACT_TYPE_ATTRIBUTE, "jar")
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
