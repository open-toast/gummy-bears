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

import protokt.v1.toasttab.expediter.v1.TypeDescriptor
import java.io.File

/**
 * Filters coreLib classes down to the APIs that D8 desugars, based on a list produced by R8's
 * `DesugaredMethodsList` for a specific API level.
 *
 * Each line of the list is either a class name, meaning that the whole class is desugared, or
 * `class#member`, meaning that only that member is. Methods are listed with their JVM descriptor
 * (`name(params)returnType`) and fields by name only. Constructors are never listed.
 *
 * [DesugaredMethodsCorrections] are applied to the list first.
 */
class DesugaredMethodsFilter(
    desugaredMethods: File,
    apiLevel: Int,
) {
    /** Classes listed without any member qualifiers (e.g. `java/util/Optional`). */
    private val fullClasses: Set<String>

    /** Members of the classes that are only listed with individual members. */
    private val partialClasses: Map<String, Members>

    /** Classes referenced by a listed method signature but not necessarily listed themselves. */
    private val referencedTypes: Set<String>

    private class Members {
        val methods = mutableSetOf<String>()
        val fields = mutableSetOf<String>()
    }

    init {
        val full = mutableSetOf<String>()
        val partial = mutableMapOf<String, Members>()
        val referenced = mutableSetOf<String>()

        val listed =
            desugaredMethods
                .readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

        for (trimmed in DesugaredMethodsCorrections.apply(listed, apiLevel)) {
            val hashIndex = trimmed.indexOf('#')
            if (hashIndex < 0) {
                full.add(trimmed)
            } else {
                val members = partial.getOrPut(trimmed.substring(0, hashIndex)) { Members() }
                val member = trimmed.substring(hashIndex + 1)

                if (member.contains("(")) {
                    members.methods.add(member)
                    objectTypePattern.findAll(member).mapTo(referenced) { it.groupValues[1] }
                } else {
                    members.fields.add(member)
                }
            }
        }

        // A class listed in full needs no member-level filtering.
        full.forEach { partial.remove(it) }

        fullClasses = full
        partialClasses = partial
        referencedTypes = referenced
    }

    /**
     * Filters a [TypeDescriptor] based on the list. Returns `null` if the class should be
     * excluded entirely.
     *
     * A fully listed class is returned unchanged. For a partially listed class, the methods and
     * fields that are not listed are stripped; constructors are preserved, because the list
     * never mentions them.
     */
    fun filter(type: TypeDescriptor): TypeDescriptor? {
        if (type.name in fullClasses) {
            return type
        }

        val members = partialClasses[type.name]

        if (members != null) {
            return type.copy {
                methods =
                    type.methods.filter { method ->
                        val ref = method.requireRef
                        ref.name + ref.signature in members.methods || ref.name == "<init>" || ref.name == "<clinit>"
                    }
                fields = type.fields.filter { it.requireRef.name in members.fields }
            }
        }

        // Nested classes without members of their own, such as marker interfaces, are not
        // listed. They are desugared together with the class that contains them.
        if (topLevelClass(type.name) in fullClasses) {
            return type
        }

        return if (type.name in referencedTypes) {
            type.copy {
                methods = emptyList()
                fields = emptyList()
            }
        } else {
            null
        }
    }

    private fun topLevelClass(name: String): String {
        val dollarIndex = name.indexOf('$')
        return if (dollarIndex >= 0) name.substring(0, dollarIndex) else name
    }

    private companion object {
        val objectTypePattern = Regex("L([^;]+);")
    }
}
