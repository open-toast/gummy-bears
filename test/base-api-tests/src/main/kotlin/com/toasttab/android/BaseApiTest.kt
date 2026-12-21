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

package com.toasttab.android

import com.toasttab.android.signature.test.D8Result
import com.toasttab.android.signature.test.D8Runner
import com.toasttab.expediter.Expediter
import com.toasttab.expediter.ignore.Ignore
import com.toasttab.expediter.issue.Issue
import com.toasttab.expediter.parser.TypeParsers
import com.toasttab.expediter.provider.ClasspathApplicationTypesProvider
import com.toasttab.expediter.provider.InMemoryPlatformTypeProvider
import com.toasttab.expediter.roots.RootSelector
import com.toasttab.expediter.scanner.ClasspathScanner
import com.toasttab.expediter.types.ClassfileSource
import com.toasttab.expediter.types.ClassfileSourceType
import org.junit.jupiter.api.io.TempDir
import strikt.api.expectThat
import strikt.assertions.isEmpty
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Some D8 backports call the platform member they stand in for behind an SDK_INT check, e.g.
 * the backport of Build.getMajorSdkVersion calls the real method when SDK_INT >= 36. The call is
 * safe at runtime, but the member is missing from older SDKs, so the reference is reported as
 * an issue. Only these references, made from the synthetic classes D8 generates to hold
 * backports, are ignored.
 */
private object GuardedPlatformAccess : Ignore {
    private const val FORK_JOIN_POOL = "java/util/concurrent/ForkJoinPool"

    // ForkJoinPool itself is missing below API 21
    private val guardedTypes = setOf(FORK_JOIN_POOL)

    private val guardedMembers =
        setOf(
            // ExecutorService.close(), guarded by SDK_INT >= 24
            "$FORK_JOIN_POOL#commonPool",
            // guarded by SDK_INT >= 36
            "android/os/Build#getMajorSdkVersion",
            "android/os/Build#getMinorSdkVersion",
            "android/os/Build\$VERSION#SDK_INT_FULL",
        )

    // D8 names the synthetic classes after the class that uses the backport, with a numeric suffix
    private val syntheticBackportHolder = Regex("com/toasttab/android/stub/\\w+\\$\\d+")

    override fun ignore(issue: Issue): Boolean {
        if (issue.caller?.matches(syntheticBackportHolder) != true) {
            return false
        }

        return when (issue) {
            is Issue.MissingMember -> "${issue.member.targetType}#${issue.member.ref.name}" in guardedMembers
            is Issue.MissingType -> issue.target in guardedTypes
            else -> false
        }
    }
}

open class BaseApiTest {
    @TempDir
    lateinit var output: Path

    /**
     * Run D8 and capture desugaring warnings
     */
    fun runD8(apiLevel: Int): D8Result {
        val sdk = Paths.get(System.getProperty("sdk"))
        val jar = Paths.get(System.getProperty("jar"))

        return D8Runner.run(apiLevel, sdk, jar, output)
    }

    /**
     * Validate the output of d8 against the Android SDK using Expediter.
     * This should return calls to APIs not present in the SDK that have not been desugared by d8.
     * Note that we are explicitly excluding Unsafe because it's not explicitly present in the Android SDKs.
     */
    fun runExpediter(result: D8Result): Set<Issue> =
        Expediter(
            ignore =
                Ignore.Or(
                    Ignore.TargetStartsWith("sun/misc/Unsafe"),
                    GuardedPlatformAccess,
                ),
            appTypes =
                ClasspathApplicationTypesProvider(
                    listOf(
                        ClassfileSource(result.output.toFile(), ClassfileSourceType.UNKNOWN),
                    ),
                ),
            platformTypeProvider =
                InMemoryPlatformTypeProvider(
                    ClasspathScanner(listOf(ClassfileSource(result.sdk.toFile(), ClassfileSourceType.UNKNOWN)))
                        .scan { stream, s -> TypeParsers.typeDescriptor(stream) },
                ),
            rootSelector = RootSelector.All,
        ).findIssues()

    fun testDesugaring(apiLevel: Int) {
        val result = runD8(apiLevel)

        expectThat(result.desugaringWarnings).isEmpty()
        expectThat(runExpediter(result)).isEmpty()
    }
}
