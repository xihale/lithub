package com.lithub.android.core.network

import com.lithub.android.core.network.di.NetworkModule
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubRequestDtoSerializationTest {
    private val json = NetworkModule.provideJson()

    @Test
    fun `create issue request omits labels assignees and milestone for non-collaborators`() {
        val raw =
            json.encodeToString(
                GitHubCreateIssueRequestDto(
                    title = "Crash on startup",
                    body = "Steps to reproduce",
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)

        assertEquals("Crash on startup", obj.getValue("title").jsonPrimitive.content)
        assertEquals("Steps to reproduce", obj.getValue("body").jsonPrimitive.content)
        assertFalse("Expected labels to be omitted, got: $raw", obj.containsKey("labels"))
        assertFalse("Expected assignees to be omitted, got: $raw", obj.containsKey("assignees"))
        assertFalse("Expected milestone to be omitted, got: $raw", obj.containsKey("milestone"))
    }

    @Test
    fun `create issue request encodes labels assignees and milestone for collaborators`() {
        val raw =
            json.encodeToString(
                GitHubCreateIssueRequestDto(
                    title = "Support YAML forms",
                    body = "Rendered form body",
                    labels = listOf("enhancement", "triage"),
                    assignees = listOf("octocat"),
                    milestone = 4,
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)

        assertEquals("Support YAML forms", obj.getValue("title").jsonPrimitive.content)
        assertEquals("Rendered form body", obj.getValue("body").jsonPrimitive.content)
        assertEquals(
            listOf("enhancement", "triage"),
            obj.getValue("labels").jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(
            listOf("octocat"),
            obj.getValue("assignees").jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(4, obj.getValue("milestone").jsonPrimitive.int)
    }

    @Test
    fun `mark notifications read always encodes read boolean`() {
        val raw = json.encodeToString(GitHubMarkNotificationsReadRequestDto(read = true))
        val obj = json.decodeFromString<JsonObject>(raw)

        assertTrue("Expected 'read' key to be serialized, got: $raw", obj.containsKey("read"))
        assertEquals(true, obj.getValue("read").jsonPrimitive.boolean)
    }

    @Test
    fun `merge pull request always encodes merge_method even when squash`() {
        val raw = json.encodeToString(GitHubMergePullRequestRequestDto(mergeMethod = "squash"))
        val obj = json.decodeFromString<JsonObject>(raw)

        assertTrue("Expected 'merge_method' key to be serialized, got: $raw", obj.containsKey("merge_method"))
        assertEquals("squash", obj.getValue("merge_method").jsonPrimitive.content)
        assertFalse("Expected null commit_title to remain omitted, got: $raw", obj.containsKey("commit_title"))
    }

    @Test
    fun `repo subscription always encodes both subscribed and ignored booleans`() {
        val watchRaw = json.encodeToString(GitHubRepoSubscriptionRequestDto(subscribed = true, ignored = false))
        val watchObj = json.decodeFromString<JsonObject>(watchRaw)
        assertEquals(true, watchObj.getValue("subscribed").jsonPrimitive.boolean)
        assertEquals(false, watchObj.getValue("ignored").jsonPrimitive.boolean)

        val ignoreRaw = json.encodeToString(GitHubRepoSubscriptionRequestDto(subscribed = false, ignored = true))
        val ignoreObj = json.decodeFromString<JsonObject>(ignoreRaw)
        assertEquals(false, ignoreObj.getValue("subscribed").jsonPrimitive.boolean)
        assertEquals(true, ignoreObj.getValue("ignored").jsonPrimitive.boolean)
    }

    @Test
    fun `thread subscription always encodes ignored boolean`() {
        val raw = json.encodeToString(GitHubThreadSubscriptionRequestDto(ignored = true))
        val obj = json.decodeFromString<JsonObject>(raw)

        assertTrue("Expected 'ignored' key to be serialized, got: $raw", obj.containsKey("ignored"))
        assertEquals(true, obj.getValue("ignored").jsonPrimitive.boolean)
    }

    @Test
    fun `create repository always encodes private and auto_init booleans`() {
        val raw =
            json.encodeToString(
                GitHubCreateRepoRequestDto(
                    name = "lithub",
                    private = false,
                    autoInit = true,
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)

        assertEquals("lithub", obj.getValue("name").jsonPrimitive.content)
        assertEquals(false, obj.getValue("private").jsonPrimitive.boolean)
        assertEquals(true, obj.getValue("auto_init").jsonPrimitive.boolean)
    }

    @Test
    fun `set labels request always encodes labels even when empty`() {
        val emptyRaw = json.encodeToString(GitHubSetLabelsRequestDto(labels = emptyList()))
        val emptyObj = json.decodeFromString<JsonObject>(emptyRaw)
        assertTrue("Expected 'labels' key to be serialized, got: $emptyRaw", emptyObj.containsKey("labels"))
        assertTrue(emptyObj.getValue("labels").jsonArray.isEmpty())

        val filledRaw = json.encodeToString(GitHubSetLabelsRequestDto(labels = listOf("bug", "p0")))
        val filledObj = json.decodeFromString<JsonObject>(filledRaw)
        assertEquals(
            listOf("bug", "p0"),
            filledObj.getValue("labels").jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `update issue assignees always encodes assignees even when empty`() {
        val raw = json.encodeToString(GitHubUpdateIssueAssigneesRequestDto(assignees = emptyList()))
        val obj = json.decodeFromString<JsonObject>(raw)
        assertTrue("Expected 'assignees' key to be serialized, got: $raw", obj.containsKey("assignees"))
        assertTrue(obj.getValue("assignees").jsonArray.isEmpty())
    }

    @Test
    fun `update issue milestone explicitly encodes null when clearing and integer when setting`() {
        val clearRaw = json.encodeToString(GitHubUpdateIssueMilestoneRequestDto(milestone = null))
        val clearObj = json.decodeFromString<JsonObject>(clearRaw)
        assertTrue(
            "Expected 'milestone' key to be serialized as null, got: $clearRaw",
            clearObj.containsKey("milestone"),
        )
        assertEquals(JsonNull, clearObj.getValue("milestone"))

        val setRaw = json.encodeToString(GitHubUpdateIssueMilestoneRequestDto(milestone = 7))
        val setObj = json.decodeFromString<JsonObject>(setRaw)
        assertEquals(7, setObj.getValue("milestone").jsonPrimitive.int)
    }

    @Test
    fun `update issue request encodes non-null assignees and milestone while omitting defaults`() {
        val raw =
            json.encodeToString(
                GitHubUpdateIssueRequestDto(
                    assignees = emptyList(),
                    milestone = 4,
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)
        assertTrue(obj.containsKey("assignees"))
        assertTrue(obj.getValue("assignees").jsonArray.isEmpty())
        assertEquals(4, obj.getValue("milestone").jsonPrimitive.int)
        assertFalse(obj.containsKey("title"))
        assertFalse(obj.containsKey("body"))
        assertFalse(obj.containsKey("state"))
        assertFalse(obj.containsKey("state_reason"))

        val closeRaw =
            json.encodeToString(
                GitHubUpdateIssueRequestDto(
                    state = "closed",
                    stateReason = "not_planned",
                ),
            )
        val closeObj = json.decodeFromString<JsonObject>(closeRaw)
        assertEquals("closed", closeObj.getValue("state").jsonPrimitive.content)
        assertEquals("not_planned", closeObj.getValue("state_reason").jsonPrimitive.content)
    }

    @Test
    fun `requested reviewers always encodes reviewers list`() {
        val raw = json.encodeToString(GitHubRequestedReviewersRequestDto(reviewers = listOf("alice", "bob")))
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals(
            listOf("alice", "bob"),
            obj.getValue("reviewers").jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `requested reviewers encodes team_reviewers alongside reviewers`() {
        val raw =
            json.encodeToString(
                GitHubRequestedReviewersRequestDto(
                    reviewers = listOf("maya"),
                    teamReviewers = listOf("android-core", "security-review"),
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals(listOf("maya"), obj.getValue("reviewers").jsonArray.map { it.jsonPrimitive.content })
        assertEquals(
            listOf("android-core", "security-review"),
            obj.getValue("team_reviewers").jsonArray.map { it.jsonPrimitive.content },
        )
    }

    @Test
    fun `update branch request encodes expected_head_sha`() {
        val raw = json.encodeToString(GitHubUpdateBranchRequestDto(expectedHeadSha = "abc123def"))
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals("abc123def", obj.getValue("expected_head_sha").jsonPrimitive.content)
    }

    @Test
    fun `pull request dto deserializes mergeable_state and requested_teams`() {
        val payload =
            """
            {
              "id": 418,
              "number": 418,
              "title": "Add OAuth token refresh interceptor",
              "state": "open",
              "mergeable_state": "behind",
              "head": { "ref": "feat/token-refresh", "sha": "deadbeef123" },
              "base": { "ref": "main", "sha": "cafebabe456" },
              "requested_teams": [
                { "id": 10, "name": "Android Core", "slug": "android-core" }
              ]
            }
            """.trimIndent()
        val dto = json.decodeFromString<GitHubPullRequestDto>(payload)
        assertEquals("behind", dto.mergeableState)
        assertEquals("deadbeef123", dto.head.sha)
        assertEquals(listOf("android-core"), dto.requestedTeams.map { it.slug })
    }

    @Test
    fun `update comment always encodes body`() {
        val raw = json.encodeToString(GitHubUpdateCommentRequestDto(body = "Updated comment"))
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals("Updated comment", obj.getValue("body").jsonPrimitive.content)
    }

    @Test
    fun `create pull request always encodes draft false and required fields`() {
        val raw =
            json.encodeToString(
                GitHubCreatePullRequestRequestDto(
                    title = "Add triage controls",
                    body = null,
                    head = "feat/triage",
                    base = "main",
                    draft = false,
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals("Add triage controls", obj.getValue("title").jsonPrimitive.content)
        assertEquals("feat/triage", obj.getValue("head").jsonPrimitive.content)
        assertEquals("main", obj.getValue("base").jsonPrimitive.content)
        assertTrue("Expected 'draft' key to be serialized even when false, got: $raw", obj.containsKey("draft"))
        assertEquals(false, obj.getValue("draft").jsonPrimitive.boolean)
        assertFalse("Expected null body to remain omitted, got: $raw", obj.containsKey("body"))

        val draftRaw =
            json.encodeToString(
                GitHubCreatePullRequestRequestDto(
                    title = "WIP",
                    body = "Details",
                    head = "wip",
                    base = "main",
                    draft = true,
                ),
            )
        val draftObj = json.decodeFromString<JsonObject>(draftRaw)
        assertEquals("Details", draftObj.getValue("body").jsonPrimitive.content)
        assertEquals(true, draftObj.getValue("draft").jsonPrimitive.boolean)
    }

    @Test
    fun `workflow dispatch always encodes ref and omits empty inputs`() {
        val raw = json.encodeToString(GitHubWorkflowDispatchRequestDto(ref = "main"))
        val obj = json.decodeFromString<JsonObject>(raw)
        assertTrue("Expected 'ref' key to be serialized, got: $raw", obj.containsKey("ref"))
        assertEquals("main", obj.getValue("ref").jsonPrimitive.content)
        assertFalse("Expected 'inputs' key to be omitted when null, got: $raw", obj.containsKey("inputs"))
    }

    @Test
    fun `workflow dispatch encodes inputs as string values when present`() {
        val raw =
            json.encodeToString(
                GitHubWorkflowDispatchRequestDto(
                    ref = "release/v1",
                    inputs =
                        mapOf(
                            "version" to "1.2.3",
                            "dry_run" to "true",
                            "replicas" to "3",
                        ),
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals("release/v1", obj.getValue("ref").jsonPrimitive.content)
        val inputsObj = obj.getValue("inputs") as JsonObject
        assertEquals("1.2.3", inputsObj.getValue("version").jsonPrimitive.content)
        assertEquals("true", inputsObj.getValue("dry_run").jsonPrimitive.content)
        assertEquals("3", inputsObj.getValue("replicas").jsonPrimitive.content)
    }

    @Test
    fun `lock issue request encodes lock_reason when provided and omits when null`() {
        val withReason =
            json.decodeFromString<JsonObject>(
                json.encodeToString(LockIssueRequestDto(lockReason = "resolved")),
            )
        assertEquals("resolved", withReason.getValue("lock_reason").jsonPrimitive.content)

        val withoutReason =
            json.decodeFromString<JsonObject>(
                json.encodeToString(LockIssueRequestDto(lockReason = null)),
            )
        assertFalse(withoutReason.containsKey("lock_reason"))
    }

    @Test
    fun `update repo request encodes only non-null fields including empty strings`() {
        val raw =
            json.encodeToString(
                GitHubUpdateRepoRequestDto(
                    description = "",
                    hasWiki = false,
                    deleteBranchOnMerge = true,
                ),
            )
        val obj = json.decodeFromString<JsonObject>(raw)
        assertEquals("", obj.getValue("description").jsonPrimitive.content)
        assertEquals(false, obj.getValue("has_wiki").jsonPrimitive.boolean)
        assertEquals(true, obj.getValue("delete_branch_on_merge").jsonPrimitive.boolean)
        assertFalse(obj.containsKey("homepage"))
        assertFalse(obj.containsKey("private"))
        assertFalse(obj.containsKey("default_branch"))
        assertFalse(obj.containsKey("archived"))
    }

    @Test
    fun `merge pull request encodes commit_title and commit_message when provided and omits when null`() {
        val withFieldsRaw =
            json.encodeToString(
                GitHubMergePullRequestRequestDto(
                    mergeMethod = "squash",
                    commitTitle = "feat: add merge fields (#42)",
                    commitMessage = "Includes policy filtering and branch cleanup.",
                ),
            )
        val withFieldsObj = json.decodeFromString<JsonObject>(withFieldsRaw)
        assertEquals("squash", withFieldsObj.getValue("merge_method").jsonPrimitive.content)
        assertEquals("feat: add merge fields (#42)", withFieldsObj.getValue("commit_title").jsonPrimitive.content)
        assertEquals(
            "Includes policy filtering and branch cleanup.",
            withFieldsObj.getValue("commit_message").jsonPrimitive.content,
        )

        val withoutFieldsRaw =
            json.encodeToString(
                GitHubMergePullRequestRequestDto(
                    mergeMethod = "rebase",
                    commitTitle = null,
                    commitMessage = null,
                ),
            )
        val withoutFieldsObj = json.decodeFromString<JsonObject>(withoutFieldsRaw)
        assertEquals("rebase", withoutFieldsObj.getValue("merge_method").jsonPrimitive.content)
        assertFalse(withoutFieldsObj.containsKey("commit_title"))
        assertFalse(withoutFieldsObj.containsKey("commit_message"))
    }

    @Test
    fun `pull request branch deserializes optional head repo full_name`() {
        val withRepo =
            json.decodeFromString<GitHubPullRequestBranchDto>(
                """{"ref":"feat/merge","sha":"abc123","repo":{"full_name":"xihale/lithub","private":false}}""",
            )
        assertEquals("feat/merge", withRepo.ref)
        assertEquals("abc123", withRepo.sha)
        assertEquals("xihale/lithub", withRepo.repo?.fullName)

        val withoutRepo =
            json.decodeFromString<GitHubPullRequestBranchDto>(
                """{"ref":"feat/deleted-fork","sha":"def456","repo":null}""",
            )
        assertEquals("feat/deleted-fork", withoutRepo.ref)
        assertEquals(null, withoutRepo.repo)
    }
}
