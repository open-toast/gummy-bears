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
import strikt.assertions.isNotEmpty
import java.io.File
import java.util.zip.GZIPInputStream

class Api28HttpLegacyDescriptorsTest {
    companion object {
        private val descriptors by lazy {
            GZIPInputStream(File(System.getProperty("httpLegacyDescriptors")).inputStream()).use {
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

    @Test
    fun `http legacy descriptors include the Apache HTTP client and its dependencies`() {
        expectThat(typeNames).contains(
            "org/apache/http/client/HttpClient",
            "org/apache/http/impl/client/DefaultHttpClient",
            "org/apache/commons/codec/binary/Hex",
            "org/apache/commons/logging/LogFactory",
        )
    }

    @Test
    fun `http legacy descriptors exclude classes from android jar`() {
        expectThat(typeNames.filter { it.startsWith("org/apache/http/") }).isNotEmpty()
        expectThat(typeNames).doesNotContain("org/apache/http/params/HttpParams")
    }
}
