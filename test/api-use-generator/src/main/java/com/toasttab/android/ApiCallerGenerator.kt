/*
 * Copyright (c) 2020. Toast Inc.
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

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.ajalt.clikt.parameters.types.int
import com.palantir.javapoet.ArrayTypeName
import com.palantir.javapoet.ClassName
import com.palantir.javapoet.FieldSpec
import com.palantir.javapoet.JavaFile
import com.palantir.javapoet.MethodSpec
import com.palantir.javapoet.TypeName
import com.palantir.javapoet.TypeSpec
import com.toasttab.android.signature.transform.DesugarClassNameTransformer
import com.toasttab.android.signature.transform.MinApiInfo
import com.toasttab.android.signature.transform.MinApiReader
import javassist.ClassPool
import javassist.CtClass
import javassist.CtPrimitiveType
import javassist.bytecode.ClassFile
import javassist.bytecode.Descriptor
import javassist.bytecode.FieldInfo
import javassist.bytecode.MethodInfo
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.lang.Exception
import java.util.jar.JarFile
import javax.lang.model.element.Modifier

private class Stub(
    val classFile: ClassFile,
    val minApi: MinApiInfo,
)

class ApiCallerGenerator : CliktCommand() {
    private val jar: List<String> by option(help = "jar with APIs").multiple()
    private val output: String by option(help = "output directory for generated classes").required()
    private val apiLevel: Int by option("--api-level", help = "only call stubs available at this Android API level").int().required()

    private fun listClasses(jar: File): Sequence<Stub> {
        val jf = JarFile(jar)
        return jf.entries().asSequence().filter { it.name.endsWith(".class") }.map {
            val bytes = jf.getInputStream(it).use { s -> s.readBytes() }

            Stub(ClassFile(DataInputStream(ByteArrayInputStream(bytes))), MinApiReader.read(bytes))
        }
    }

    /**
     * Methods of the stub that are available at [apiLevel], per the stub's `@MinApi` annotations.
     */
    private fun Stub.availableMethods() =
        classFile.methods.filter {
            it.isMethod && minApi.isMethodAvailable(it.name, it.descriptor, apiLevel)
        }

    /**
     * Static fields of the stub that are read at runtime. Compile-time constants are left out:
     * javac inlines them, so a caller would not contain a reference for D8 to desugar.
     */
    private fun Stub.availableFields() =
        if (minApi.isTypeAvailable(apiLevel)) {
            classFile.fields.filter {
                javassist.Modifier.isPublic(it.accessFlags) && javassist.Modifier.isStatic(it.accessFlags) && it.constantValue == 0
            }
        } else {
            emptyList()
        }

    private fun CtClass.typeName(): TypeName {
        if (this is CtPrimitiveType) {
            return fqnToClassName(wrapperName).unbox()
        } else if (this.isArray) {
            return ArrayTypeName.of(this.componentType.typeName())
        } else {
            return fqnToClassName(name)
        }
    }

    private fun fqnToClassName(fqn: String): ClassName {
        // nested classes are named Outer$Nested in bytecode
        val names = fqn.substringAfterLast(".").split('$')

        return ClassName.get(fqn.substringBeforeLast("."), names.first(), *names.drop(1).toTypedArray())
    }

    private fun generateMethodStubCaller(
        method: MethodInfo,
        calleeType: TypeName,
    ): MethodSpec {
        val paramTypes = Descriptor.getParameterTypes(method.descriptor, ClassPool.getDefault())
        val returnType = Descriptor.getReturnType(method.descriptor, ClassPool.getDefault())

        val params = paramTypes.indices.joinToString { "arg$it" }
        val instruction = if (returnType == CtClass.voidType) "" else "return "

        return MethodSpec
            .methodBuilder(method.name)
            .addModifiers(Modifier.PUBLIC)
            .addException(Exception::class.java)
            .returns(returnType.typeName())
            .apply {
                paramTypes.forEachIndexed { i, p ->
                    addParameter(p.typeName(), "arg$i")
                }

                if (javassist.Modifier.isStatic(method.accessFlags)) {
                    addCode(
                        "$instruction \$T.${method.name}($params);",
                        calleeType,
                    )
                } else {
                    addCode(
                        "$instruction callee.${method.name}($params);",
                    )
                }
            }.build()
    }

    private fun generateFieldStubCaller(
        field: FieldInfo,
        calleeType: TypeName,
    ): MethodSpec =
        MethodSpec
            .methodBuilder(field.name)
            .addModifiers(Modifier.PUBLIC)
            .returns(Descriptor.toCtClass(field.descriptor, ClassPool.getDefault()).typeName())
            .addCode("return \$T.${field.name};", calleeType)
            .build()

    private fun generateStubCallers(
        name: String,
        methods: Collection<MethodInfo>,
        fields: Collection<FieldInfo>,
    ): JavaFile {
        val className = name.replace('.', '_').replace('$', '_')

        val calleeType = fqnToClassName(DesugarClassNameTransformer.transform(name))

        val builder = TypeSpec.classBuilder(className).addModifiers(Modifier.PUBLIC, Modifier.FINAL)

        for (method in methods) {
            builder.addMethod(generateMethodStubCaller(method, calleeType))
        }

        for (field in fields) {
            builder.addMethod(generateFieldStubCaller(field, calleeType))
        }

        if (methods.any { !javassist.Modifier.isStatic(it.accessFlags) }) {
            // The constructor takes Object (rather than the callee type) and casts,
            // so callers can instantiate without compile-time access to the callee
            // type. Overloading a typed constructor alongside this one would defeat
            // that: to resolve the call for an Object argument, javac would have to
            // load the callee type to check applicability of the typed overload.
            builder
                .addField(
                    FieldSpec.builder(calleeType, "callee").addModifiers(Modifier.FINAL, Modifier.PRIVATE).build(),
                ).addMethod(
                    MethodSpec
                        .constructorBuilder()
                        .addModifiers(Modifier.PUBLIC)
                        .addParameter(ClassName.OBJECT, "callee")
                        .addCode("this.callee = (\$T) callee;", calleeType)
                        .build(),
                )
        }

        return JavaFile.builder("com.toasttab.android.stub", builder.build()).build()
    }

    override fun run() {
        jar.flatMap { listClasses(File(it)) }.groupBy { it.classFile.name }.forEach { (name, stubs) ->
            val methods = stubs.flatMap { it.availableMethods() }
            val fields = stubs.flatMap { it.availableFields() }

            if (methods.isNotEmpty() || fields.isNotEmpty()) {
                generateStubCallers(name, methods, fields).writeTo(File(output))
            }
        }
    }
}

fun main(args: Array<String>) {
    ApiCallerGenerator().main(args)
}
