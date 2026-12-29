package com.lithub.android.feature.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepoWorkItemQueryParserTest {
    @Test
    fun `parses null, blank, and default open queries to defaults`() {
        assertEquals(ParsedRepoWorkItemQuery(), RepoWorkItemQueryParser.parse(null, "xihale", "lithub"))
        assertEquals(ParsedRepoWorkItemQuery(), RepoWorkItemQueryParser.parse("   ", "xihale", "lithub"))
        assertEquals(
            ParsedRepoWorkItemQuery(filterState = "open", searchQuery = ""),
            RepoWorkItemQueryParser.parse("is:open is:issue repo:xihale/lithub", "xihale", "lithub"),
        )
    }

    @Test
    fun `extracts standard state, label, author, sort, and free text`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = "is:closed label:bug author:octocat sort:comments-desc crash",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals("closed", parsed.filterState)
        assertFalse(parsed.omitStateInSearch)
        assertEquals("bug", parsed.labelFilter)
        assertEquals("octocat", parsed.authorFilter)
        assertEquals(RepoIssueSort.COMMENTS, parsed.sortOption)
        assertEquals("crash", parsed.searchQuery)
    }

    @Test
    fun `handles quoted labels, at-prefixed author, and created sort`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = """is:open label:"good first issue" author:@octocat sort:created-desc "null pointer"""",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals("open", parsed.filterState)
        assertEquals("good first issue", parsed.labelFilter)
        assertEquals("octocat", parsed.authorFilter)
        assertEquals(RepoIssueSort.CREATED, parsed.sortOption)
        assertEquals(""""null pointer"""", parsed.searchQuery)
    }

    @Test
    fun `maps is merged to closed state and omits implicit state clause`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = """is:pr is:merged assignee:octocat label:"release blocker"""",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals("closed", parsed.filterState)
        assertTrue(parsed.omitStateInSearch)
        assertEquals("release blocker", parsed.labelFilter)
        assertNull(parsed.authorFilter)
        assertEquals("is:merged assignee:octocat", parsed.searchQuery)
    }

    @Test
    fun `preserves is unmerged without forcing implicit open state`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = "is:unmerged assignee:octocat",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals("open", parsed.filterState)
        assertTrue(parsed.omitStateInSearch)
        assertEquals("is:unmerged assignee:octocat", parsed.searchQuery)
    }

    @Test
    fun `preserves explicit closed state alongside is unmerged`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = "is:closed is:unmerged",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals("closed", parsed.filterState)
        assertFalse(parsed.omitStateInSearch)
        assertEquals("is:unmerged", parsed.searchQuery)
    }

    @Test
    fun `strips redundant repo and type qualifiers while preserving other repos and multi-values`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = "repo:XIHALE/LITHUB is:issue label:bug label:enhancement -label:wontfix author:@me",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals("bug", parsed.labelFilter)
        assertNull(parsed.authorFilter)
        assertEquals("label:enhancement -label:wontfix author:@me", parsed.searchQuery)
    }

    @Test
    fun `preserves unmapped sort directions and unsupported qualifiers in residual query`() {
        val parsed =
            RepoWorkItemQueryParser.parse(
                rawQuery = """milestone:"v1.0" sort:created-asc draft:true""",
                owner = "xihale",
                repo = "lithub",
            )

        assertEquals(RepoIssueSort.UPDATED, parsed.sortOption)
        assertEquals("""milestone:"v1.0" sort:created-asc draft:true""", parsed.searchQuery)
    }
}
