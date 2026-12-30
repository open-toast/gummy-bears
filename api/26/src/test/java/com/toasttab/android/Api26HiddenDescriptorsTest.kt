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
import java.io.File
import java.util.zip.GZIPInputStream

class Api26HiddenDescriptorsTest {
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

    @Test
    fun `hidden descriptors include the built-in commons-codec`() {
        expectThat(methodNames("org/apache/commons/codec/binary/Hex")) {
            contains("encodeHex")
            doesNotContain("encodeHexString")
        }
    }

    /**
     * The Apache HTTP client was removed from android.jar in API 23 but stayed on the boot classpath until API 28.
     */
    @Test
    fun `hidden descriptors include the Apache HTTP client`() {
        expectThat(typeNames).contains(
            "org/apache/http/client/HttpClient",
            "org/apache/http/impl/client/DefaultHttpClient",
            "org/apache/commons/logging/LogFactory",
        )
    }

    @Test
    fun `hidden descriptors exclude classes from android jar`() {
        expectThat(typeNames).doesNotContain("org/apache/http/params/HttpParams")
    }
}
