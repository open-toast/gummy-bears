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

import com.toasttab.android.requiresapi.GuardedJavaTime
import com.toasttab.expediter.Expediter
import com.toasttab.expediter.ignore.Ignore
import com.toasttab.expediter.issue.Issue
import com.toasttab.expediter.provider.ClasspathApplicationTypesProvider
import com.toasttab.expediter.provider.PlatformTypeLayers
import com.toasttab.expediter.provider.VersionedPlatformTypeLayers
import com.toasttab.expediter.provider.VersionedTypeDescriptors
import com.toasttab.expediter.types.ApplicationTypeContainer
import com.toasttab.expediter.types.ClassfileSource
import com.toasttab.expediter.types.ClassfileSourceType
import com.toasttab.expediter.types.MemberAccess
import com.toasttab.expediter.types.MemberSymbolicReference
import com.toasttab.expediter.types.MethodAccessType
import org.junit.jupiter.api.Test
import strikt.api.expectThat
import strikt.assertions.containsExactlyInAnyOrder
import java.io.File

/**
 * Checks code that is annotated with `@RequiresApi` against the merged descriptors of all API levels.
 */
class RequiresApiTest {
    private val pkg = "com/toasttab/android/requiresapi"

    private val appTypes by lazy {
        val classes =
            File(
                GuardedJavaTime::class.java.protectionDomain.codeSource.location
                    .toURI(),
            )

        ApplicationTypeContainer.create(
            ClasspathApplicationTypesProvider(listOf(ClassfileSource(classes, ClassfileSourceType.UNKNOWN)))
                .types()
                .filter { it.name.startsWith("$pkg/") },
        )
    }

    private fun findIssues(
        kind: String,
        minSdk: Int,
    ): Set<Issue> {
        val descriptors = VersionedTypeDescriptors(VersionedDescriptors(kind).merged)

        return Expediter(
            Ignore.NOTHING,
            appTypes,
            VersionedPlatformTypeLayers(minSdk, descriptors.versions) { PlatformTypeLayers(descriptors.forVersion(it)) },
        ).findIssues()
    }

    private fun missingInstant(caller: String) = Issue.MissingType("$pkg/$caller", "java/time/Instant")

    private val missingToList =
        Issue.MissingMember(
            "$pkg/InsufficientlyGuardedStreamToList",
            MemberAccess.MethodAccess(
                "java/util/stream/Stream",
                null,
                MemberSymbolicReference("toList", "()Ljava/util/List;"),
                MethodAccessType.INTERFACE,
            ),
        )

    @Test
    fun `code is checked against the API level that it requires`() {
        expectThat(findIssues("platform", 21)).containsExactlyInAnyOrder(
            missingInstant("UnguardedJavaTime"),
            missingInstant("InsufficientlyGuardedJavaTime"),
            missingToList,
        )
    }

    @Test
    fun `code is checked against minSdk when it requires an earlier API level`() {
        expectThat(findIssues("platform", 26)).containsExactlyInAnyOrder(missingToList)
        expectThat(findIssues("platform", 34)).containsExactlyInAnyOrder()
    }

    @Test
    fun `code is checked against the API level that it requires with core library desugaring`() {
        // java.time is desugared at API 21.
        //
        // Stream.toList() is desugared up to API 33, but core library desugaring is only described up to API 27.
        // Later API levels are described without it, so the call that requires API 33 is reported.
        expectThat(findIssues("coreLib2", 21)).containsExactlyInAnyOrder(missingToList)
    }
}
