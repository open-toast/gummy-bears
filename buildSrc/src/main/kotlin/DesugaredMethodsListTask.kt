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
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.File
import java.util.zip.ZipFile
import javax.inject.Inject

/**
 * Runs R8's `DesugaredMethodsList` tool to list the APIs that D8 desugars for a given minimum
 * API level when core library desugaring is enabled. This is the same list that the Android
 * Gradle Plugin generates for lint.
 *
 * Each line of the output is either a class name (the whole class is supported) or
 * `class#member` (only that method or field is supported).
 */
@CacheableTask
abstract class DesugaredMethodsListTask @Inject constructor(
    private val exec: ExecOperations
) : DefaultTask() {
    /**
     * The R8 jar that provides `DesugaredMethodsList` and the desugaring logic.
     */
    @get:Classpath
    abstract val r8Classpath: ConfigurableFileCollection

    /**
     * The `desugar_jdk_libs_configuration` jar. The desugared library specification is read
     * from the `META-INF/desugar/d8/desugar.json` entry.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val desugaredLibraryConfiguration: ConfigurableFileCollection

    /**
     * The `desugar_jdk_libs` jar with the implementation of the desugared library.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val desugaredLibrary: ConfigurableFileCollection

    /**
     * The `android.jar` that an app would be compiled against. Only APIs present in this jar
     * are listed.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val compileSdk: ConfigurableFileCollection

    /**
     * The minimum Android API level that the listed APIs are desugared for.
     */
    @get:Input
    abstract val minApi: Property<Int>

    @get:OutputFile
    abstract val output: RegularFileProperty

    @TaskAction
    fun generate() {
        val specification = extractSpecification()

        exec.javaexec {
            classpath = r8Classpath
            mainClass.set(MAIN_CLASS)

            args = listOf(
                "--min-api",
                minApi.get().toString(),
                "--desugared-lib",
                specification.path,
                "--desugared-lib-jar",
                desugaredLibrary.singleFile.path,
                "--lib",
                compileSdk.singleFile.path,
                "--output",
                output.get().asFile.path
            )
        }
    }

    private fun extractSpecification(): File {
        val jar = desugaredLibraryConfiguration.singleFile
        val specification = File(temporaryDir, "desugar.json")

        ZipFile(jar).use { zip ->
            val entry = zip.getEntry(SPECIFICATION_ENTRY)
                ?: error("$SPECIFICATION_ENTRY not found in $jar")

            zip.getInputStream(entry).use { input ->
                specification.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }

        return specification
    }

    private companion object {
        const val MAIN_CLASS = "com.android.tools.r8.ir.desugar.desugaredlibrary.lint.DesugaredMethodsList"
        const val SPECIFICATION_ENTRY = "META-INF/desugar/d8/desugar.json"
    }
}
