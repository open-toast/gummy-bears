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

/**
 * Corrections for the places where the output of R8's `DesugaredMethodsList` differs from what
 * D8 does with core library desugaring. Each one was confirmed by running D8 on a call to the API.
 *
 * A correction only applies at its API levels, and only when [Correction.presentWith] is on the
 * generated list. The latter keeps a correction away from the flavors of the desugared library
 * that it is not relevant to.
 */
object DesugaredMethodsCorrections {
    private class Correction(
        val entry: String,
        val presentWith: String,
        val apiLevels: IntRange,
    )

    private const val STREAMS = "java/util/stream"

    /**
     * Parallel streams work from API 21, and D8 rewrites these calls for every API level below
     * 24, but the list only includes them when it is generated for API 21 exactly.
     */
    private val parallelStreams =
        listOf(
            Correction(
                "java/util/Collection#parallelStream()L$STREAMS/Stream;",
                "java/util/Collection#stream()L$STREAMS/Stream;",
                21..23,
            ),
            Correction(
                "$STREAMS/BaseStream#parallel()L$STREAMS/BaseStream;",
                "$STREAMS/BaseStream#sequential()L$STREAMS/BaseStream;",
                21..23,
            ),
        ) +
            listOf("DoubleStream", "IntStream", "LongStream").flatMap { stream ->
                listOf("BaseStream", stream).map { returnType ->
                    Correction(
                        "$STREAMS/$stream#parallel()L$STREAMS/$returnType;",
                        "$STREAMS/$stream#sequential()L$STREAMS/$stream;",
                        21..23,
                    )
                }
            }

    /**
     * APIs that D8 desugars but that are missing from the list.
     */
    private val omitted =
        parallelStreams +
            listOf(
                // When compiled against JDK 9+, getEra() returns IsoEra rather than Era. D8 retargets
                // the call on API 26 to 32, where LocalDate is not rewritten as a whole.
                Correction(
                    "java/time/LocalDate#getEra()Ljava/time/chrono/IsoEra;",
                    "java/time/LocalDate#datesUntil(Ljava/time/LocalDate;)L$STREAMS/Stream;",
                    26..32,
                ),
                // Below API 26, JapaneseEra is rewritten to the desugared library's class, which has REIWA.
                Correction(
                    "java/time/chrono/JapaneseEra#REIWA",
                    "java/time/chrono/JapaneseEra#HEISEI",
                    1..25,
                ),
            )

    /**
     * APIs that are on the list but that D8 does not desugar.
     */
    private val notDesugared =
        listOf(
            // Without core library desugaring, D8 backports Stream.ofNullable() from API 24. Once
            // Stream is handled by the desugared library on API 24 to 33, D8 leaves the call alone,
            // and the method only exists on the platform from API 34.
            Correction(
                "$STREAMS/Stream#ofNullable(Ljava/lang/Object;)L$STREAMS/Stream;",
                "$STREAMS/Stream#toList()Ljava/util/List;",
                24..33,
            ),
        )

    /**
     * Applies the corrections to the entries of a list generated for [apiLevel].
     */
    fun apply(
        listed: Set<String>,
        apiLevel: Int,
    ): Set<String> {
        fun List<Correction>.applicable() = filter { apiLevel in it.apiLevels && it.presentWith in listed }.map { it.entry }

        return listed + omitted.applicable() - notDesugared.applicable().toSet()
    }
}
