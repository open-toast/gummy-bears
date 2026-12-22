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

import protokt.v1.toasttab.expediter.v1.AccessProtection
import protokt.v1.toasttab.expediter.v1.TypeDescriptor
import java.io.File

/**
 * Filters and transforms core library desugaring types. Applies the following steps in order:
 *
 * 1. Excludes classes outside `java/` and `javax/` packages.
 * 2. Excludes non-public/protected classes and strips non-public/protected members.
 * 3. Remaps static companion methods back to instance methods.
 * 4. Filters by the list of desugared methods (if one was provided).
 *
 * Returns `null` if the type should be excluded entirely.
 */
class CoreLibFilter(
    desugaredMethods: File?,
    apiLevel: Int,
) {
    private val desugaredMethodsFilter = desugaredMethods?.let { DesugaredMethodsFilter(it, apiLevel) }

    /**
     * Methods present in the core library desugaring jar that do not exist
     * on JVM 17 and must be excluded from the signature.
     */
    private val excludedMethods: Map<String, Set<String>> =
        mapOf(
            "java/util/concurrent/ThreadLocalRandom" to setOf("nextGaussian()D"),
        )

    fun filter(type: TypeDescriptor): TypeDescriptor? {
        if (!type.isCoreLibType()) {
            return null
        }

        if (!type.protection.isPublicOrProtected()) {
            return null
        }

        val publicMembers =
            type.copy {
                methods = type.methods.filter { it.protection.isPublicOrProtected() }
                fields = type.fields.filter { it.protection.isPublicOrProtected() }
            }

        val remapped = CoreLibMethodRemapper.remap(publicMembers)

        val excluded = excludedMethods[remapped.name]
        val cleaned =
            if (excluded != null) {
                remapped.copy {
                    methods =
                        remapped.methods.filter { m ->
                            val ref = m.requireRef
                            ref.name + ref.signature !in excluded
                        }
                }
            } else {
                remapped
            }

        return if (desugaredMethodsFilter != null) desugaredMethodsFilter.filter(cleaned) else cleaned
    }

    /**
     * Filters all types of a core library jar.
     *
     * The list of desugared methods never mentions a type that declares no members of its own,
     * such as the marker interface `java.nio.file.CopyOption`, even though the type is desugared
     * together with the APIs that use it. So a type that is not on the list is still kept, without
     * its members, when a kept type extends it, implements it, or has it in a member descriptor.
     */
    fun filterAll(types: List<TypeDescriptor>): List<TypeDescriptor> {
        val kept = types.mapNotNull(::filter)

        if (desugaredMethodsFilter == null) {
            return kept
        }

        val keptNames = kept.mapTo(hashSetOf()) { it.name }

        val candidates =
            types
                .filter {
                    it.name !in keptNames && it.isCoreLibType() && it.protection.isPublicOrProtected()
                }.associateByTo(linkedMapOf()) { it.name }

        val referenced = mutableListOf<TypeDescriptor>()
        val queue = ArrayDeque(kept)

        while (queue.isNotEmpty()) {
            for (name in queue.removeFirst().referencedTypes()) {
                candidates.remove(name)?.let { type ->
                    val shell =
                        type.copy {
                            methods = emptyList()
                            fields = emptyList()
                        }

                    referenced.add(shell)
                    queue.add(shell)
                }
            }
        }

        return kept + referenced
    }
}

private val objectTypePattern = Regex("L([^;]+);")

private fun TypeDescriptor.isCoreLibType() = name.startsWith("java/") || name.startsWith("javax/")

private fun TypeDescriptor.referencedTypes(): Set<String> {
    val names = hashSetOf<String>()

    superName?.let(names::add)
    names.addAll(interfaces)

    for (member in methods + fields) {
        objectTypePattern.findAll(member.requireRef.signature).mapTo(names) { it.groupValues[1] }
    }

    return names
}

private fun AccessProtection.isPublicOrProtected() = this == AccessProtection.PUBLIC || this == AccessProtection.PROTECTED
