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
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Describes the classes of a library that ships with Android but is not a part of `android.jar`,
 * e.g. `org.apache.http.legacy`.
 */
@CacheableTask
abstract class LibraryDescriptorsTask @Inject constructor(
    private val exec: ExecOperations
) : DefaultTask() {
    @get:Classpath
    abstract val classpath: ConfigurableFileCollection

    @get:Classpath
    abstract val library: ConfigurableFileCollection

    /**
     * `android.jar` of the same API level. Its classes are left out of the output.
     */
    @get:Classpath
    abstract val sdk: ConfigurableFileCollection

    /**
     * If not empty, only the classes whose internal names start with one of the prefixes are described.
     */
    @get:Input
    abstract val includePrefixes: ListProperty<String>

    @get:Input
    abstract val outputDescription: Property<String>

    @get:OutputFile
    abstract val expediterOutput: RegularFileProperty

    @TaskAction
    fun exec() {
        exec.javaexec {
            mainClass.set("com.toasttab.android.descriptors.LibraryTypeDescriptorBuilderKt")
            classpath = this@LibraryDescriptorsTask.classpath

            args = buildList {
                addAll(listOf("--library", library.singleFile.path))
                addAll(listOf("--sdk", sdk.singleFile.path))
                addAll(listOf("--expediter-output", expediterOutput.get().asFile.path))
                addAll(listOf("--description", outputDescription.get()))
                addAll(includePrefixes.get().flatMap { listOf("--include-prefix", it) })
            }
        }
    }
}
