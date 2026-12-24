package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GitHubNamesTest {
    @Test
    fun namesAndAddressesAreRead() {
        listOf(
            "octocat/Hello-World",
            " https://github.com/octocat/Hello-World.git ",
            "github.com/octocat/Hello-World/tree/main?tab=readme",
            "git@github.com:octocat/Hello-World.git",
        ).forEach { assertEquals("octocat/Hello-World", GitHubNames.parse(it), it) }
    }

    @Test
    fun nothingElseReachesTheCommandLine() {
        listOf("", "hello", "a/b/c", "a/..", "-x/y", "a/b;id", "a/\$(id)", "a/b c", "a/`id`", "a/\"b", "https://example.com/a/b")
            .forEach { assertNull(GitHubNames.parse(it), it) }
    }
}
