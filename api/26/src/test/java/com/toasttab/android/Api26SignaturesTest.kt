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

class Api26SignaturesTest {
    companion object {
        private fun signatures(name: String) =
            ObjectInputStream(GZIPInputStream(File(System.getProperty(name)).inputStream())).use {
                generateSequence { it.readObject() as Clazz? }.toList()
            }

        private val coreLibSignatures2 by lazy {
            signatures("coreLibSignatures2")
        }
    }

    /**
     * java.time is not desugared from API 26, and REIWA was only added to the platform in API 30
     */
    @Test
    fun `core lib v2 signatures exclude JapaneseEra#REIWA`() {
        val era = coreLibSignatures2.find { it.name == "java/time/chrono/JapaneseEra" }

        expectThat(era).isNotNull().and {
            get { signatures }.doesNotContain("REIWA#Ljava/time/chrono/JapaneseEra;")
        }
    }

    /**
     * D8 retargets the JDK 9+ variant of getEra(), which returns IsoEra rather than Era
     */
    @Test
    fun `core lib v2 signatures include LocalDate#getEra() returning IsoEra`() {
        val localDate = coreLibSignatures2.find { it.name == "java/time/LocalDate" }

        expectThat(localDate).isNotNull().and {
            get { signatures }.contains("getEra()Ljava/time/chrono/IsoEra;")
        }
    }

    @Test
    fun `core lib v2 signatures include Duration#toSeconds()`() {
        val duration = coreLibSignatures2.find { it.name == "java/time/Duration" }

        expectThat(duration).isNotNull().and {
            get { signatures }.contains("toSeconds()J")
        }
    }
}
