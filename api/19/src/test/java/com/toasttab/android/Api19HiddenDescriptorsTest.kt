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

import org.junit.jupiter.api.Test
import protokt.v1.toasttab.expediter.v1.TypeDescriptors
import strikt.api.expectThat
import strikt.assertions.contains
import strikt.assertions.doesNotContain
import strikt.assertions.isEmpty
import java.io.File
import java.util.zip.GZIPInputStream

class Api19HiddenDescriptorsTest {
    companion object {
        private val descriptors by lazy {
            GZIPInputStream(File(System.getProperty("hiddenDescriptors")).inputStream()).use {
                TypeDescriptors.deserialize(it)
            }
        }

        private val typeNames by lazy {
            descriptors.types.map { it.name }
        }

        private fun methodNames(type: String) =
            descriptors.types
                .single { it.name == type }
                .methods
                .map { it.requireRef.name }
    }

    /**
     * The framework bundles an old version of commons-codec, which shadows the version bundled with an application.
     */
    @Test
    fun `hidden descriptors include the built-in commons-codec`() {
        expectThat(methodNames("org/apache/commons/codec/binary/Hex")) {
            contains("encodeHex")
            doesNotContain("encodeHexString")
        }
    }

    @Test
    fun `hidden descriptors exclude classes from android jar`() {
        expectThat(typeNames).doesNotContain("org/apache/commons/logging/Log")
    }

    /**
     * At this API level, the Apache HTTP client is a public API.
     */
    @Test
    fun `hidden descriptors only include commons classes`() {
        expectThat(typeNames.filter { !it.startsWith("org/apache/commons/") }).isEmpty()
    }
}
