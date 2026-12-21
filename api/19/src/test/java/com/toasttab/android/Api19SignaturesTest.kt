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
import strikt.assertions.all
import strikt.assertions.contains
import strikt.assertions.doesNotContain
import strikt.assertions.isA
import strikt.assertions.isNotNull
import strikt.assertions.isNull
import java.io.File
import java.io.ObjectInputStream
import java.util.zip.GZIPInputStream

class Api19SignaturesTest {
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
    fun `signatures include Integer#hashCode(int)`() {
        val integer = signatures.find { it.name == "java/lang/Integer" }

        expectThat(integer).isNotNull().and {
            get { signatures }.contains("hashCode(I)I")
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
    fun `signatures do not include Unsafe#storeFence`() {
        val integer = signatures.find { it.name == "sun/misc/Unsafe" }

        expectThat(integer).isNotNull().and {
            get { signatures }.doesNotContain("storeFence()V")
        }
    }

    /**
     * The no-arg constructor that javac adds to a stub class is not a backported API
     */
    @Test
    fun `signatures do not include constructors of stub classes`() {
        expectThat(signatures.find { it.name == "java/lang/Integer" }).isNotNull().and {
            get { signatures }.doesNotContain("<init>()V")
        }

        expectThat(signatures.find { it.name == "java/util/List" }).isNotNull().and {
            get { signatures }.doesNotContain("<init>()V")
        }
    }

    /**
     * D8 backports TypedArray#close below API 31, where it was added
     */
    @Test
    fun `signatures include TypedArray#close`() {
        expectThat(signatures.find { it.name == "android/content/res/TypedArray" }).isNotNull().and {
            get { signatures }.contains("close()V")
            // from the SDK, to make sure the stub is merged into the SDK class
            get { signatures }.contains("recycle()V")
        }
    }

    @Test
    fun `signatures include SparseArray#set`() {
        expectThat(signatures.find { it.name == "android/util/SparseArray" }).isNotNull().and {
            get { signatures }.contains("set(ILjava/lang/Object;)V")
        }
    }

    /**
     * D8 backports the major and minor SDK version APIs below API 36, where they were added
     */
    @Test
    fun `signatures include full SDK version APIs`() {
        expectThat(signatures.find { it.name == "android/os/Build" }).isNotNull().and {
            get { signatures }.contains("getMajorSdkVersion(I)I")
            get { signatures }.contains("getMinorSdkVersion(I)I")
        }

        expectThat(signatures.find { it.name == "android/os/Build\$VERSION" }).isNotNull().and {
            get { signatures }.contains("SDK_INT_FULL#I")
            get { signatures }.contains("SDK_INT#I")
        }

        expectThat(signatures.find { it.name == "android/os/Build\$VERSION_CODES_FULL" }).isNotNull().and {
            get { signatures }.contains("VANILLA_ICE_CREAM#I")
        }
    }

    /**
     * D8 only backports Optional methods starting at API 24, where Optional exists
     */
    @Test
    fun `signatures do not include Optional`() {
        expectThat(signatures.find { it.name == "java/util/Optional" }).isNull()
    }

    /**
     * D8 only backports ThreadLocal#withInitial starting at API 24, where Supplier exists
     */
    @Test
    fun `signatures do not include ThreadLocal#withInitial`() {
        val threadLocal = signatures.find { it.name == "java/lang/ThreadLocal" }

        expectThat(threadLocal).isNotNull().and {
            get { signatures }.doesNotContain("withInitial(Ljava/util/function/Supplier;)Ljava/lang/ThreadLocal;")
        }
    }

    @Test
    fun `core lib v2 signatures include Stream#count()`() {
        val stream = coreLibSignatures2.find { it.name == "java/util/stream/Stream" }

        expectThat(stream).isNotNull().and {
            get { signatures }.contains("count()J")
        }
    }

    @Test
    fun `core lib v2 signatures include Base64$Decoder#decode`() {
        val stream = coreLibSignatures2.find { it.name == "java/util/Base64\$Decoder" }

        expectThat(stream).isNotNull().and {
            get { signatures }.contains("decode([B)[B")
        }
    }

    @Test
    fun `signatures use HashSet`() {
        expectThat(signatures).all {
            get { signatures }.isA<HashSet<*>>()
        }
    }

    @Test
    fun `core lib v2 signatures use HashSet`() {
        expectThat(coreLibSignatures2).all {
            get { signatures }.isA<HashSet<*>>()
        }
    }
}
