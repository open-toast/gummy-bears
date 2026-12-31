/*
 * Copyright (c) 2026. Toast Inc.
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

plugins {
    id("publishing-conventions")
    id("kotlin-conventions")
}

group = "com.toasttab.android"
version = rootProject.version

val apiLevels = 19..37

// core library desugaring is only described up to this API level; later levels are described without it
val coreLibApiLevels = 19..27

val hiddenApiLevels = apiLevels.first until HTTP_LEGACY_OPTIONAL_API
val httpLegacyApiLevels = HTTP_LEGACY_OPTIONAL_API..apiLevels.last

val generator = configurations.create(Configurations.GENERATOR)

dependencies {
    add(Configurations.GENERATOR, project(":signature-builder"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.launcher)
    testImplementation(libs.strikt.core)
    testImplementation(libs.expediter.core)
    testImplementation(libs.protobuf.java)
}

/**
 * Resolves the descriptors of a kind from the projects of individual API levels.
 */
fun descriptors(name: String, kind: String, levels: IntRange) = configurations.create("_${name}_descriptors_") {
    isCanBeConsumed = false

    for (level in levels) {
        project.dependencies.add(
            this.name,
            project.dependencies.project(mapOf("path" to ":api:$level", "configuration" to Configurations.descriptorElements(kind))),
        )
    }
}

class Versioned(
    val kind: String,
    val description: String,
    val sources: List<Configuration>,
    val emptyLevels: List<Int> = emptyList(),
) {
    val classifier = kind.takeUnless { it == DescriptorKinds.platform }
    val output = layout.buildDirectory.file("$kind.expediter")
    val taskName = "build${kind.replaceFirstChar { it.uppercase() }}Descriptors"
}

val platformAfterCoreLib =
    descriptors("platformAfterCoreLib", DescriptorKinds.platform, (coreLibApiLevels.last + 1)..apiLevels.last)

val versioned =
    listOf(
        Versioned(DescriptorKinds.platform, "Android API", listOf(descriptors("platform", DescriptorKinds.platform, apiLevels))),
    ) +
        listOf("coreLib2" to "2.x", "coreLib2Minimal" to "2.x Minimal", "coreLib2Nio" to "2.x NIO").map { (kind, flavor) ->
            Versioned(
                kind,
                "Android API with Core Library Desugaring $flavor",
                listOf(descriptors(kind, kind, coreLibApiLevels), platformAfterCoreLib),
            )
        } +
        listOf(
            Versioned(
                Classifiers.hidden,
                "Hidden boot classpath classes of Android",
                listOf(descriptors(Classifiers.hidden, Classifiers.hidden, hiddenApiLevels)),
                httpLegacyApiLevels.toList(),
            ),
            Versioned(
                Classifiers.httpLegacy,
                "org.apache.http.legacy library of Android",
                listOf(descriptors(Classifiers.httpLegacy, Classifiers.httpLegacy, httpLegacyApiLevels)),
                hiddenApiLevels.toList(),
            ),
        )

val versionedTasks =
    versioned.associateWith { v ->
        tasks.register<VersionedDescriptorsTask>(v.taskName) {
            classpath.from(generator)
            v.sources.forEach(::from)
            emptyApiLevels.set(v.emptyLevels)
            outputDescription.set(v.description)
            expediterOutput.set(v.output)
        }
    }

publishing.publications.named<MavenPublication>(Publications.MAIN) {
    // the descriptors of all API levels, as opposed to gummy-bears-api-N
    artifactId = "gummy-bears-api"

    versioned.forEach { v ->
        artifact(v.output) {
            extension = "expediter"
            classifier = v.classifier
            builtBy(versionedTasks.getValue(v))
        }
    }
}

/**
 * Tells the tests where the merged descriptors of each kind are and what they were merged from.
 */
class VersionedDescriptorArguments(
    @get:Input val kind: String,
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) val merged: Provider<RegularFile>,
    @get:InputFiles @get:PathSensitive(PathSensitivity.ABSOLUTE) val sources: FileCollection,
    @get:Internal val levels: Provider<List<String>>,
    @get:Input val emptyLevels: List<Int>,
) : CommandLineArgumentProvider {
    override fun asArguments() =
        listOf(
            "-Dversioned.$kind=${merged.get().asFile.path}",
            "-Dsources.$kind=${levels.get().joinToString(",")}",
            "-Dempty.$kind=${emptyLevels.joinToString(",")}",
        )
}

tasks {
    test {
        useJUnitPlatform()

        versioned.forEach { v ->
            val levels = objects.listProperty<String>()

            v.sources.forEach { levels.addAll(it.apiLevels()) }

            jvmArgumentProviders.add(
                VersionedDescriptorArguments(v.kind, v.output, files(v.sources), levels, v.emptyLevels),
            )
        }

        dependsOn(versionedTasks.values)
    }
}
