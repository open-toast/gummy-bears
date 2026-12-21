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
import java.io.File
import java.io.ObjectInputStream
import java.util.zip.GZIPInputStream

class Api23SignaturesTest {
    companion object {
        private fun signatures(name: String) =
            ObjectInputStream(GZIPInputStream(File(System.getProperty(name)).inputStream())).use {
                generateSequence { it.readObject() as Clazz? }.toList()
            }

        private val coreLibSignatures2 by lazy {
            signatures("coreLibSignatures2")
        }

        private val coreLibSignatures2Minimal by lazy {
            signatures("coreLibSignatures2Minimal")
        }
    }

    /**
     * D8 rewrites parallel stream calls below API 24, but R8's list of desugared methods
     * only includes them for API 21.
     */
    @Test
    fun `core lib v2 signatures include Collection#parallelStream()`() {
        val collection = coreLibSignatures2.find { it.name == "java/util/Collection" }

        expectThat(collection).isNotNull().and {
            get { signatures }.contains("parallelStream()Ljava/util/stream/Stream;")
        }
    }

    @Test
    fun `core lib v2 signatures include IntStream#parallel()`() {
        val stream = coreLibSignatures2.find { it.name == "java/util/stream/IntStream" }

        expectThat(stream).isNotNull().and {
            get { signatures }.contains("parallel()Ljava/util/stream/IntStream;")
        }
    }

    /**
     * The core library holds some backported methods in Desugar* classes, e.g. DesugarDuration,
     * whose own constructors are not constructors of the class they are merged into.
     */
    @Test
    fun `core lib v2 signatures do not include constructors of Desugar classes`() {
        expectThat(coreLibSignatures2.find { it.name == "java/time/Duration" }).isNotNull().and {
            get { signatures }.contains("toSeconds()J")
            get { signatures }.doesNotContain("<init>()V")
        }

        expectThat(coreLibSignatures2.find { it.name == "java/time/chrono/IsoChronology" }).isNotNull().and {
            get { signatures }.doesNotContain("<init>()V")
        }
    }

    /**
     * The minimal flavor does not include streams
     */
    @Test
    fun `core lib v2 minimal signatures exclude Collection#parallelStream()`() {
        val collection = coreLibSignatures2Minimal.find { it.name == "java/util/Collection" }

        expectThat(collection).isNotNull().and {
            get { signatures }.doesNotContain("parallelStream()Ljava/util/stream/Stream;")
        }
    }

    /**
     * Map.Entry's static methods are only available from API 24, and the minimal flavor
     * does not desugar them.
     */
    @Test
    fun `core lib v2 minimal signatures exclude Map$Entry#comparingByKey()`() {
        val entry = coreLibSignatures2Minimal.find { it.name == "java/util/Map\$Entry" }

        expectThat(entry).isNotNull().and {
            get { signatures }.doesNotContain("comparingByKey()Ljava/util/Comparator;")
        }
    }

    @Test
    fun `core lib v2 signatures include JapaneseEra#REIWA`() {
        val era = coreLibSignatures2.find { it.name == "java/time/chrono/JapaneseEra" }

        expectThat(era).isNotNull().and {
            get { signatures }.contains("REIWA#Ljava/time/chrono/JapaneseEra;")
        }
    }
}
