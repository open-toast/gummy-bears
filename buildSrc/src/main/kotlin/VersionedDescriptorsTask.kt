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

import org.gradle.api.DefaultTask
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Merges the Expediter descriptors of individual API levels into the descriptors of all API levels.
 */
abstract class VersionedDescriptorsTask @Inject constructor(
    private val exec: ExecOperations
) : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    /**
     * The descriptors of individual API levels. The files are all named alike, so they are told apart by path.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    abstract val descriptors: ConfigurableFileCollection

    /**
     * The API level of each of the [descriptors], as `level=file`.
     */
    @get:Internal
    abstract val apiLevels: ListProperty<String>

    /**
     * API levels that are described but have no types, e.g. the levels at which a library is not a part of Android.
     */
    @get:Input
    abstract val emptyApiLevels: ListProperty<Int>

    @get:Input
    abstract val outputDescription: Property<String>

    @get:OutputFile
    abstract val expediterOutput: RegularFileProperty

    /**
     * Adds the descriptors that a configuration resolves to. The API level of each file is the name of the project
     * that it comes from.
     */
    fun from(configuration: Configuration) {
        descriptors.from(configuration)
        apiLevels.addAll(configuration.apiLevels())
    }

    @TaskAction
    fun exec() {
        exec.javaexec {
            mainClass.set("com.toasttab.android.descriptors.VersionedTypeDescriptorBuilderKt")
            classpath = this@VersionedDescriptorsTask.classpath

            args = buildList {
                addAll(apiLevels.get().flatMap { listOf("--api-level", it) })
                addAll(emptyApiLevels.get().flatMap { listOf("--empty-api-level", it.toString()) })
                addAll(listOf("--expediter-output", expediterOutput.get().asFile.path))
                addAll(listOf("--description", outputDescription.get()))
            }
        }
    }
}

/**
 * @return the files that the configuration resolves to as `level=file`, where the level is the name of the project
 * that the file comes from
 */
fun Configuration.apiLevels() = incoming.artifacts.resolvedArtifacts.map { artifacts ->
    artifacts.map { "${(it.id.componentIdentifier as ProjectComponentIdentifier).projectName}=${it.file.path}" }
}
