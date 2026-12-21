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

import org.junit.jupiter.api.Test
import protokt.v1.toasttab.expediter.v1.AccessDeclaration
import protokt.v1.toasttab.expediter.v1.AccessProtection
import protokt.v1.toasttab.expediter.v1.MemberDescriptor
import protokt.v1.toasttab.expediter.v1.SymbolicReference
import protokt.v1.toasttab.expediter.v1.TypeDescriptors
import protokt.v1.toasttab.expediter.v1.TypeExtensibility
import protokt.v1.toasttab.expediter.v1.TypeFlavor
import strikt.api.expectThat
import strikt.assertions.contains
import strikt.assertions.doesNotContain
import strikt.assertions.isEqualTo
import strikt.assertions.isNotNull
import java.io.File
import java.util.zip.GZIPInputStream

class Api19TypeDescriptorsTest {
    companion object {
        private fun descriptors(name: String) =
            GZIPInputStream(File(System.getProperty(name)).inputStream()).use {
                TypeDescriptors.deserialize(it)
            }

        private val descriptors by lazy {
            descriptors("platformDescriptors")
        }

        private val coreLibDescriptors2 by lazy {
            descriptors("platformCoreLibDescriptors2")
        }
    }

    @Test
    fun `type descriptors include Integer#hashCode(int)`() {
        val integer = descriptors.types.find { it.name == "java/lang/Integer" }

        expectThat(integer).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "hashCode"
                            signature = "(I)I"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.STATIC
                },
            )
        }
    }

    @Test
    fun `core lib v2 type descriptors include Stream#count()`() {
        val stream = coreLibDescriptors2.types.find { it.name == "java/util/stream/Stream" }

        expectThat(stream).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "count"
                            signature = "()J"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.INSTANCE
                },
            )
        }
    }

    /**
     * java.util.Base64 is included in desugar_jdk_libs starting with version 2.0.4
     */
    @Test
    fun `core lib v2 type descriptors include Base64$Decoder#decode`() {
        val decoder = coreLibDescriptors2.types.find { it.name == "java/util/Base64\$Decoder" }

        expectThat(decoder).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "decode"
                            signature = "([B)[B"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.INSTANCE
                },
            )
        }
    }

    /**
     * Standard desugared methods (from DesugarInteger etc.) must be preserved in coreLib
     * signatures even when filtering by the list of desugared methods is applied.
     */
    @Test
    fun `core lib v2 type descriptors include Integer#hashCode(int)`() {
        val integer = coreLibDescriptors2.types.find { it.name == "java/lang/Integer" }

        expectThat(integer).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "hashCode"
                            signature = "(I)I"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.STATIC
                },
            )
        }
    }

    /**
     * Internal `sun/nio/fs` classes from the coreLib JAR are excluded by the desugared methods filter
     * because they are not public desugared APIs.
     */
    @Test
    fun `core lib v2 excludes internal sun nio fs classes`() {
        val provider = coreLibDescriptors2.types.find { it.name == "sun/nio/fs/LinuxFileSystemProvider" }
        val detector = coreLibDescriptors2.types.find { it.name == "sun/nio/fs/MimeTypesFileTypeDetector" }

        expectThat(provider).isEqualTo(null)
        expectThat(detector).isEqualTo(null)
    }

    /**
     * Tests an edge case in merging type descriptors, where multiple versions of `IntStream`
     * are provided; one is an interface, and another one is a class
     */
    @Test
    fun `core lib v2 IntStream is an interface`() {
        val stream = coreLibDescriptors2.types.find { it.name == "java/util/stream/IntStream" }

        expectThat(stream).isNotNull().and {
            get { flavor }.isEqualTo(TypeFlavor.INTERFACE)
            get { extensibility }.isEqualTo(TypeExtensibility.NOT_FINAL)
        }
    }

    /**
     * Tests an edge case in merging type descriptors, where multiple versions of `Character`
     * are provided; one is final, and another one is not
     */
    @Test
    fun `core lib v2 Character is final`() {
        val character = coreLibDescriptors2.types.find { it.name == "java/lang/Character" }

        expectThat(character).isNotNull().and {
            get { extensibility }.isEqualTo(TypeExtensibility.FINAL)
        }
    }

    @Test
    fun `core lib v2 type descriptors include remapped Duration#toSeconds()`() {
        val duration = coreLibDescriptors2.types.find { it.name == "java/time/Duration" }

        expectThat(duration).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "toSeconds"
                            signature = "()J"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.INSTANCE
                },
            )
        }
    }

    @Test
    fun `core lib v2 type descriptors include remapped AtomicInteger#getAndUpdate()`() {
        val atomicInt = coreLibDescriptors2.types.find { it.name == "java/util/concurrent/atomic/AtomicInteger" }

        expectThat(atomicInt).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "getAndUpdate"
                            signature = "(Ljava/util/function/IntUnaryOperator;)I"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.INSTANCE
                },
            )
        }
    }

    @Test
    fun `core lib v2 type descriptors include LocalDate#datesUntil()`() {
        val localDate = coreLibDescriptors2.types.find { it.name == "java/time/LocalDate" }

        expectThat(localDate).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "datesUntil"
                            signature = "(Ljava/time/LocalDate;)Ljava/util/stream/Stream;"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.INSTANCE
                },
            )
        }
    }

    @Test
    fun `core lib v2 type descriptors include ConcurrentHashMap`() {
        val chm = coreLibDescriptors2.types.find { it.name == "java/util/concurrent/ConcurrentHashMap" }

        expectThat(chm).isNotNull()
    }

    @Test
    fun `core lib v2 type descriptors include AtomicReference#compareAndSet()`() {
        val atomicRef = coreLibDescriptors2.types.find { it.name == "java/util/concurrent/atomic/AtomicReference" }

        expectThat(atomicRef).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "compareAndSet"
                            signature = "(Ljava/lang/Object;Ljava/lang/Object;)Z"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.INSTANCE
                },
            )
        }
    }

    @Test
    fun `core lib v2 type descriptors include Instant`() {
        val instant = coreLibDescriptors2.types.find { it.name == "java/time/Instant" }

        expectThat(instant).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "now"
                            signature = "()Ljava/time/Instant;"
                        }
                    protection = AccessProtection.PUBLIC
                    declaration = AccessDeclaration.STATIC
                },
            )
        }
    }

    @Test
    fun `descriptors include Unsafe#getInt`() {
        val integer = descriptors.types.find { it.name == "sun/misc/Unsafe" }

        expectThat(integer).isNotNull().and {
            get { methods }.contains(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "getInt"
                            signature = "(Ljava/lang/Object;J)I"
                        }
                    declaration = AccessDeclaration.INSTANCE
                    protection = AccessProtection.PUBLIC
                },
            )
        }
    }

    @Test
    fun `descriptors do not include Unsafe#storeFence`() {
        val integer = descriptors.types.find { it.name == "sun/misc/Unsafe" }

        expectThat(integer).isNotNull().and {
            get { methods }.doesNotContain(
                MemberDescriptor {
                    ref =
                        SymbolicReference {
                            name = "storeFence"
                            signature = "()V"
                        }
                    declaration = AccessDeclaration.INSTANCE
                    protection = AccessProtection.PUBLIC
                },
            )
        }
    }
}
