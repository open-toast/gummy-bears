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

package com.toasttab.android.signature.transform

import org.objectweb.asm.AnnotationVisitor
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

/**
 * The `@MinApi` restrictions declared by a stub class.
 */
class MinApiInfo(
    private val type: Int?,
    private val methods: Map<String, Int>,
) {
    fun isTypeAvailable(apiLevel: Int) = (type ?: 0) <= apiLevel

    fun isMethodAvailable(
        name: String,
        descriptor: String,
        apiLevel: Int,
    ) = isTypeAvailable(apiLevel) && (methods[name + descriptor] ?: 0) <= apiLevel
}

/**
 * Reads `@MinApi` annotations from the bytecode of a stub class. Both the signature builder and
 * the caller generator use this, so that tests exercise exactly the stubs a signature is built from.
 */
object MinApiReader {
    private const val MIN_API_DESCRIPTOR = "Lcom/toasttab/android/signature/MinApi;"

    fun read(bytes: ByteArray): MinApiInfo {
        var type: Int? = null
        val methods = hashMapOf<String, Int>()

        ClassReader(bytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitAnnotation(
                    descriptor: String,
                    visible: Boolean,
                ) = minApiVisitor(descriptor) { type = it }

                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ) = object : MethodVisitor(Opcodes.ASM9) {
                    override fun visitAnnotation(
                        annotationDescriptor: String,
                        visible: Boolean,
                    ) = minApiVisitor(annotationDescriptor) { methods[name + descriptor] = it }
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )

        return MinApiInfo(type, methods)
    }

    private fun minApiVisitor(
        descriptor: String,
        onValue: (Int) -> Unit,
    ): AnnotationVisitor? =
        if (descriptor == MIN_API_DESCRIPTOR) {
            object : AnnotationVisitor(Opcodes.ASM9) {
                override fun visit(
                    name: String?,
                    value: Any?,
                ) {
                    if (name == "value" && value is Int) {
                        onValue(value)
                    }
                }
            }
        } else {
            null
        }
}
