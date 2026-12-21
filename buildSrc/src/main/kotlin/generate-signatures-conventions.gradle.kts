/*
 * Copyright (c) 2025. Toast Inc.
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

plugins {
    id("kotlin-conventions")
}

repositories {
    androidSdk()
}

configurations {
    create(Configurations.ANDROID_SDK)
    create(Configurations.GENERATOR)
    create(Configurations.CALLER_GENERATOR)
    create(Configurations.STANDARD_DESUGARED)
}

dependencies {
    extractSdk()

    add(Configurations.GENERATOR, project(":signature-builder"))
    add(Configurations.CALLER_GENERATOR, project(":test:api-use-generator"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.register<TypeDescriptorsTask>(Tasks.signatures) {
    classpath = configurations.getByName(Configurations.GENERATOR)
    sdk = configurations.getByName(Configurations.ANDROID_SDK)
    desugar = configurations.getByName(Configurations.STANDARD_DESUGARED)
    animalSnifferOutput = project.layout.buildDirectory.file(Outputs.signatures)
    expediterOutput = project.layout.buildDirectory.file(Outputs.expediter)
    outputDescription = "Android API ${project.name}"
}

// Callers of the desugared API stubs available at this module's API level. Tests feed them
// through D8 to verify that the stubs are indeed desugared at that level.
val callers = sourceSets.create("callers")

val generateCallers = tasks.register<ApiCallerGeneratorTask>(Tasks.generateCallers) {
    generatorClasspath = configurations.getByName(Configurations.CALLER_GENERATOR)
    sugar = configurations.getByName(Configurations.STANDARD_DESUGARED)
    output = layout.buildDirectory.dir("generated-sources/callers/java")
}

callers.java.srcDir(generateCallers.flatMap { it.output })

// Callers of android.* stubs compile against the stubs themselves, since the members they call
// are missing from the Android SDK of the API levels where D8 backports them.
configurations.named(callers.compileOnlyConfigurationName) {
    extendsFrom(configurations.getByName(Configurations.STANDARD_DESUGARED))
}

val callersJar = tasks.register<Jar>(Tasks.callersJar) {
    from(callers.output)
    archiveClassifier = "callers"
    isPreserveFileTimestamps = false
}

configurations.create(Configurations.CALLERS_ELEMENTS) {
    isCanBeConsumed = true
    isCanBeResolved = false
    outgoing.artifact(callersJar)
}

tasks {
    test {
        useJUnitPlatform()

        filesProperty("sdk", configurations.named(Configurations.ANDROID_SDK))
        fileProperty("jar", callersJar.flatMap { it.archiveFile })

        dependsOn(Tasks.signatures)
    }
}
