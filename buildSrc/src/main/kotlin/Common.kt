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

object Configurations {
    const val GENERATOR = "_generator_"
    const val CALLER_GENERATOR = "_caller_generator_"
    const val ANDROID_SDK = "_android_sdk_"
    const val HTTP_LEGACY = "_http_legacy_"
    const val DESUGARING_COMPILE_SDK = "_desugaring_compile_sdk_"
    const val R8 = "_r8_"
    const val STANDARD_DESUGARED = "_standard_desugared_signatures_"
    const val CALLERS_ELEMENTS = "_callers_elements_"

    /**
     * The consumable configuration with the Expediter descriptors of a [kind], e.g. `platform` or `coreLib2`.
     */
    fun descriptorElements(kind: String) = "_${kind}_descriptor_elements_"
}

object Publications {
    const val MAIN = "main"
}

object Pgp {
    val KEY by lazy {
        System.getenv("PGP_KEY")?.replace('$', '\n')
    }

    val PASSWORD by lazy {
        System.getenv("PGP_PASSWORD")
    }
}

object Remote {
    val USERNAME by lazy {
        System.getenv("OSSRH_USERNAME")
    }

    val PASSWORD by lazy {
        System.getenv("OSSRH_PASSWORD")
    }
}

object Tasks {
    const val signatures = "buildSignatures"
    const val hiddenDescriptors = "buildHiddenDescriptors"
    const val httpLegacyDescriptors = "buildHttpLegacyDescriptors"
    const val generateCallers = "generateCallers"
    const val callersJar = "callersJar"
}

object Outputs {
    const val signatures = "signatures.sig"
    const val expediter = "platform.expediter"
    const val hidden = "hidden.expediter"
    const val httpLegacy = "httpLegacy.expediter"
}

object DescriptorKinds {
    const val platform = "platform"
}

object Classifiers {
    const val hidden = "hidden"
    const val httpLegacy = "httpLegacy"
}
