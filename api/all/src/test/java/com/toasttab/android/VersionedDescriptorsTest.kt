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

import com.toasttab.expediter.provider.atVersion
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import protokt.v1.toasttab.expediter.v1.AccessDeclaration
import protokt.v1.toasttab.expediter.v1.AccessProtection
import protokt.v1.toasttab.expediter.v1.MemberDescriptor
import protokt.v1.toasttab.expediter.v1.TypeDescriptor
import protokt.v1.toasttab.expediter.v1.TypeDescriptors
import protokt.v1.toasttab.expediter.v1.TypeExtensibility
import protokt.v1.toasttab.expediter.v1.TypeFlavor
import strikt.api.expectThat
import strikt.assertions.containsExactly
import strikt.assertions.isEmpty
import strikt.assertions.isEqualTo

class VersionedDescriptorsTest {
    private data class Member(
        val name: String,
        val signature: String,
        val protection: AccessProtection,
        val declaration: AccessDeclaration,
    )

    /**
     * A type as Expediter sees it: members are looked up by name and signature, and their order only matters
     * if a member is declared more than once, in which case the first declaration counts.
     */
    private data class NormalizedType(
        val superName: String?,
        val interfaces: List<String>,
        val protection: AccessProtection,
        val flavor: TypeFlavor,
        val extensibility: TypeExtensibility,
        val fields: Set<Member>,
        val methods: Set<Member>,
    )

    private fun List<MemberDescriptor>.normalized() =
        distinctBy { it.requireRef.name to it.requireRef.signature }
            .mapTo(hashSetOf()) { Member(it.requireRef.name, it.requireRef.signature, it.protection, it.declaration) }

    private fun TypeDescriptor.normalized() =
        NormalizedType(superName, interfaces, protection, flavor, extensibility, fields.normalized(), methods.normalized())

    private fun TypeDescriptors.normalized() = types.associate { it.name to it.normalized() }

    @ParameterizedTest
    @ValueSource(strings = ["platform", "coreLib2", "coreLib2Minimal", "coreLib2Nio", "hidden", "httpLegacy"])
    fun `descriptors of every API level are restored from the merged descriptors`(kind: String) {
        val descriptors = VersionedDescriptors(kind)

        expectThat(descriptors.merged.versions).containsExactly((19..37).toList())
        expectThat((descriptors.sources.keys + descriptors.emptyLevels).sorted()).containsExactly((19..37).toList())

        for ((level, source) in descriptors.sources) {
            val restored = descriptors.merged.atVersion(level).normalized()
            val original = VersionedDescriptors.read(source).normalized()

            // comparing the names first keeps the failure readable
            expectThat(restored.keys).describedAs("types of $kind at API $level").isEqualTo(original.keys)
            expectThat(restored).describedAs("$kind at API $level").isEqualTo(original)
        }

        for (level in descriptors.emptyLevels) {
            expectThat(descriptors.merged.atVersion(level).types).describedAs("types of $kind at API $level").isEmpty()
        }
    }
}
