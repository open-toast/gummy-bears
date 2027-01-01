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

import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.invoke
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.project

plugins {
    id("publishing-conventions")
    id("generate-signatures-conventions")
}

group = "com.toasttab.android"
version = rootProject.version

val api = project.name.toInt()

apiLevel(api)

// Up to API 27, org.apache.http.legacy is on the boot classpath, but most or all of it is hidden, i.e. missing
// from android.jar. From API 28, it is a shared library that applications request with <uses-library>.
val httpLegacyOptional = api >= HTTP_LEGACY_OPTIONAL_API
val httpLegacyTask = if (httpLegacyOptional) Tasks.httpLegacyDescriptors else Tasks.hiddenDescriptors
val httpLegacyOutput = layout.buildDirectory.file(if (httpLegacyOptional) Outputs.httpLegacy else Outputs.hidden)

val httpLegacyLibrary = httpLegacyLibrary(api)

tasks.register<LibraryDescriptorsTask>(httpLegacyTask) {
    classpath.from(configurations.named(Configurations.GENERATOR))
    library.from(httpLegacyLibrary)
    sdk.from(configurations.named(Configurations.ANDROID_SDK))
    expediterOutput = httpLegacyOutput

    if (httpLegacyOptional) {
        outputDescription = "org.apache.http.legacy library of Android API $api"
    } else {
        outputDescription = "Hidden boot classpath classes of Android API $api"

        if (api < HTTP_LEGACY_MIN_API) {
            // the jar comes from a later SDK; the Apache HTTP client itself is in android.jar at this API level
            includePrefixes.add("org/apache/commons/")
        }
    }
}

dependencies {
    add(Configurations.STANDARD_DESUGARED, project(":desugared-signatures:basic"))
    add(Configurations.STANDARD_DESUGARED, project(":desugared-signatures:unsafe"))

    testImplementation(project(":test:d8-runner"))
    testImplementation(project(":test:base-api-tests"))

    testImplementation(libs.strikt.core)
    testImplementation(libs.expediter.core)
    testImplementation(libs.protobuf.java)
    testImplementation(libs.animalSniffer)
}

publishing.publications.named<MavenPublication>(Publications.MAIN) {
    artifact(layout.buildDirectory.file(Outputs.signatures)) {
        extension = "signature"
        builtBy(tasks.named(Tasks.signatures))
    }

    artifact(layout.buildDirectory.file(Outputs.expediter)) {
        extension = "expediter"
        builtBy(tasks.named(Tasks.signatures))
    }

    artifact(httpLegacyOutput) {
        extension = "expediter"
        classifier = if (httpLegacyOptional) Classifiers.httpLegacy else Classifiers.hidden
        builtBy(tasks.named(httpLegacyTask))
    }
}

descriptorElements(DescriptorKinds.platform, layout.buildDirectory.file(Outputs.expediter), Tasks.signatures)
descriptorElements(if (httpLegacyOptional) Classifiers.httpLegacy else Classifiers.hidden, httpLegacyOutput, httpLegacyTask)

tasks {
    test {
        fileProperty("platformDescriptors", layout.buildDirectory.file(Outputs.expediter))
        fileProperty("signatures", layout.buildDirectory.file(Outputs.signatures))
        fileProperty(if (httpLegacyOptional) "httpLegacyDescriptors" else "hiddenDescriptors", httpLegacyOutput)

        dependsOn(httpLegacyTask)
    }
}
