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

package com.toasttab.android.descriptors

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.ajalt.clikt.parameters.types.int
import com.toasttab.expediter.provider.TypeDescriptorCompactor
import protokt.v1.toasttab.expediter.v1.TypeDescriptors
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Merges the descriptors of individual API levels into a single set of descriptors of all API levels.
 */
class VersionedTypeDescriptorBuilder : CliktCommand() {
    private val apiLevel: List<String> by option(
        "--api-level",
        help = "descriptors of an API level, as level=file",
    ).multiple()
    private val emptyApiLevel: List<Int> by option(
        "--empty-api-level",
        help = "an API level that is described but has no types",
    ).int().multiple()
    private val description: String by option(help = "description").required()
    private val expediterOutput: String by option(help = "expediter-output").required()

    override fun run() {
        val files =
            apiLevel.associate {
                it.substringBefore('=').toInt() to File(it.substringAfter('='))
            }

        val levels =
            files.mapValues { (_, file) ->
                GZIPInputStream(file.inputStream().buffered()).use { stream ->
                    TypeDescriptors.deserialize(stream).types
                }
            } + emptyApiLevel.associateWith { emptyList() }

        val compacted = TypeDescriptorCompactor.compact(description, levels)

        val output = File(expediterOutput).absoluteFile

        output.parentFile.mkdirs()

        GZIPOutputStream(output.outputStream()).use { stream ->
            compacted.serialize(stream)
        }

        val members = compacted.types.flatMap { it.fields + it.methods }

        echo(
            "$description: API levels ${compacted.versions.first()}-${compacted.versions.last()}, " +
                "${compacted.types.size} types (${compacted.types.count { it.versions.isNotEmpty() }} not in every level, " +
                "${compacted.types.count { it.variants.isNotEmpty() }} with variants), " +
                "${members.size} members (${members.count { it.versions.isNotEmpty() }} not in every level of their type), " +
                "${files.values.sumOf { it.length() }} bytes in ${files.size} files -> ${output.length()} bytes",
        )
    }
}

fun main(args: Array<String>) {
    VersionedTypeDescriptorBuilder().main(args)
}
