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
import com.toasttab.expediter.parser.TypeParsers
import com.toasttab.expediter.scanner.ClasspathScanner
import com.toasttab.expediter.types.ClassfileSource
import com.toasttab.expediter.types.ClassfileSourceType
import protokt.v1.toasttab.expediter.v1.TypeDescriptor
import protokt.v1.toasttab.expediter.v1.TypeDescriptors
import java.io.File
import java.util.zip.GZIPOutputStream

/**
 * Describes the classes of a library that ships with Android but is not a part of `android.jar`,
 * leaving out the classes that `android.jar` already has.
 */
class LibraryTypeDescriptorBuilder : CliktCommand() {
    private val library: String by option(help = "library jar").required()
    private val sdk: String by option(help = "SDK jar, the classes of which are left out").required()
    private val includePrefix: List<String> by option(
        "--include-prefix",
        help = "only describe the classes whose internal names start with one of the prefixes",
    ).multiple()
    private val description: String by option(help = "description").required()
    private val expediterOutput: String by option(help = "expediter-output").required()

    private fun describe(jar: String): List<TypeDescriptor> =
        ClasspathScanner(
            listOf(ClassfileSource(File(jar), ClassfileSourceType.UNKNOWN)),
        ).scan { stream, _ -> TypeParsers.typeDescriptor(stream) }

    override fun run() {
        val sdkTypes = describe(sdk).mapTo(hashSetOf()) { it.name }

        val libraryTypes =
            describe(library)
                .filter { it.name !in sdkTypes }
                .filter { type -> includePrefix.isEmpty() || includePrefix.any { type.name.startsWith(it) } }
                .sortedBy { it.name }

        File(expediterOutput).absoluteFile.run {
            parentFile.mkdirs()

            GZIPOutputStream(outputStream()).use { stream ->
                TypeDescriptors {
                    description = this@LibraryTypeDescriptorBuilder.description
                    types = libraryTypes
                }.serialize(stream)
            }
        }
    }
}

fun main(args: Array<String>) {
    LibraryTypeDescriptorBuilder().main(args)
}
