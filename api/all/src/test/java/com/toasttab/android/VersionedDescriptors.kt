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

package com.toasttab.android

import protokt.v1.toasttab.expediter.v1.TypeDescriptors
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * The merged descriptors of a kind and the descriptors of individual API levels that they were merged from.
 */
class VersionedDescriptors(
    val kind: String,
) {
    val merged: TypeDescriptors by lazy { read(File(System.getProperty("versioned.$kind"))) }

    /**
     * The descriptors that were merged, by API level.
     */
    val sources: Map<Int, File> by lazy {
        System.getProperty("sources.$kind").split(',').associate {
            it.substringBefore('=').toInt() to File(it.substringAfter('='))
        }
    }

    /**
     * API levels that are described but have no types.
     */
    val emptyLevels: List<Int> by lazy {
        System
            .getProperty("empty.$kind")
            .split(',')
            .filter { it.isNotEmpty() }
            .map { it.toInt() }
    }

    companion object {
        val KINDS = listOf("platform", "coreLib2", "coreLib2Minimal", "coreLib2Nio", "hidden", "httpLegacy")

        fun read(file: File): TypeDescriptors = GZIPInputStream(file.inputStream().buffered()).use { TypeDescriptors.deserialize(it) }
    }
}
