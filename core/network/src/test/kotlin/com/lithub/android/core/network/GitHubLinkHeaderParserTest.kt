package com.lithub.android.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubLinkHeaderParserTest {
    @Test
    fun `hasNextPage returns true when Link header contains rel next`() {
        val header =
            """<https://api.github.com/search/repositories?q=kotlin&page=2>; rel="next", <https://""" +
                """api.github.com/search/repositories?q=kotlin&page=5>; rel="last""""

        assertTrue(GitHubLinkHeaderParser.hasNextPage(header, itemCount = 5, perPage = 20))
        assertEquals(2, GitHubLinkHeaderParser.parseNextPageNumber(header))
        assertEquals(5, GitHubLinkHeaderParser.parseLastPageNumber(header))
    }

    @Test
    fun `hasNextPage returns false on last page when Link header has only prev and first`() {
        val header =
            """<https://api.github.com/repos/a/b/issues?page=2>; rel="prev", <https://api.github.com/repos/a/b/""" +
                """issues?page=1>; rel="first""""

        assertFalse(GitHubLinkHeaderParser.hasNextPage(header, itemCount = 30, perPage = 30))
        assertNull(GitHubLinkHeaderParser.parseNextPageNumber(header))
    }

    @Test
    fun `hasNextPage falls back to itemCount vs perPage when Link header is null or blank`() {
        assertTrue(GitHubLinkHeaderParser.hasNextPage(null, itemCount = 20, perPage = 20))
        assertTrue(GitHubLinkHeaderParser.hasNextPage("   ", itemCount = 31, perPage = 30))
        assertFalse(GitHubLinkHeaderParser.hasNextPage(null, itemCount = 19, perPage = 20))
        assertFalse(GitHubLinkHeaderParser.hasNextPage("", itemCount = 0, perPage = 20))
    }

    @Test
    fun `parseRelUrl handles unquoted rel and extra whitespace`() {
        val header = " <https://api.github.com/users/octocat/repos?per_page=30&page=3> ; rel=next "

        assertEquals(
            "https://api.github.com/users/octocat/repos?per_page=30&page=3",
            GitHubLinkHeaderParser.parseRelUrl(header, "next"),
        )
        assertEquals(3, GitHubLinkHeaderParser.parseNextPageNumber(header))
    }
}
