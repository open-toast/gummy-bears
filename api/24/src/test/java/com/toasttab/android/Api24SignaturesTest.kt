/*
 * Copyright (c) 2023. Toast Inc.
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

import org.codehaus.mojo.animal_sniffer.Clazz
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.contains
import strikt.assertions.doesNotContain
import strikt.assertions.isNotNull
import strikt.assertions.isNull
import java.io.File
import java.io.ObjectInputStream
import java.util.zip.GZIPInputStream

class Api24SignaturesTest {
    companion object {
        private fun signatures(name: String) =
            ObjectInputStream(GZIPInputStream(File(System.getProperty(name)).inputStream())).use {
                generateSequence { it.readObject() as Clazz? }.toList()
            }

        private val signatures by lazy {
            signatures("signatures")
        }

        private val coreLibSignatures2 by lazy {
            signatures("coreLibSignatures2")
        }
    }

    @Test
    fun `signatures include Unsafe#getInt`() {
        val integer = signatures.find { it.name == "sun/misc/Unsafe" }

        expectThat(integer).isNotNull().and {
            get { signatures }.contains("getInt(Ljava/lang/Object;J)I")
        }
    }

    @Test
    fun `signatures include Unsafe#storeFence`() {
        val integer = signatures.find { it.name == "sun/misc/Unsafe" }

        expectThat(integer).isNotNull().and {
            get { signatures }.contains("storeFence()V")
        }
    }

    @Test
    fun `signatures include Optional#isEmpty`() {
        val optional = signatures.find { it.name == "java/util/Optional" }

        expectThat(optional).isNotNull().and {
            get { signatures }.contains("isEmpty()Z")
        }
    }

    @Test
    fun `signatures include ThreadLocal#withInitial`() {
        val threadLocal = signatures.find { it.name == "java/lang/ThreadLocal" }

        expectThat(threadLocal).isNotNull().and {
            get { signatures }.contains("withInitial(Ljava/util/function/Supplier;)Ljava/lang/ThreadLocal;")
        }
    }

    /**
     * D8 only backports Duration#isPositive starting at API 26, where Duration exists
     */
    @Test
    fun `signatures do not include Duration`() {
        expectThat(signatures.find { it.name == "java/time/Duration" }).isNull()
    }

    /**
     * IntSummaryStatistics is not desugared from API 24, and this constructor was only added
     * to the platform in API 33
     */
    @Test
    fun `core lib v2 signatures exclude the IntSummaryStatistics constructor with initial values`() {
        val statistics = coreLibSignatures2.find { it.name == "java/util/IntSummaryStatistics" }

        expectThat(statistics).isNotNull().and {
            get { signatures }.contains("<init>()V")
            get { signatures }.doesNotContain("<init>(JIIJ)V")
        }
    }

    /**
     * D8 does not backport Stream.ofNullable() when streams are handled by the desugared library
     */
    @Test
    fun `core lib v2 signatures exclude Stream#ofNullable()`() {
        val stream = coreLibSignatures2.find { it.name == "java/util/stream/Stream" }

        expectThat(stream).isNotNull().and {
            get { signatures }.contains("toList()Ljava/util/List;")
            get { signatures }.doesNotContain("ofNullable(Ljava/lang/Object;)Ljava/util/stream/Stream;")
        }
    }
}
