package com.selios.reend.patterns

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contrato puro de comentarios: aplanado en orden de lectura, profundidad e indentación. */
class ReEndCommentsTest {

    private fun comment(id: String, replies: List<ReEndComment> = emptyList()) = ReEndComment(
        id = id,
        author = id.uppercase(),
        timeLabel = "1 hour ago",
        body = "Body $id",
        replies = replies,
    )

    private val tree = listOf(
        comment(
            id = "a",
            replies = listOf(
                comment(
                    id = "a1",
                    replies = listOf(comment("a11")),
                ),
                comment("a2"),
            ),
        ),
        comment("b"),
    )

    @Test
    fun `flatten follows parent then replies then siblings`() {
        val flat = reEndFlattenComments(tree)
        assertEquals(listOf("a", "a1", "a11", "a2", "b"), flat.map { it.comment.id })
        assertEquals(listOf(0, 1, 2, 1, 0), flat.map { it.depth })
    }

    @Test
    fun `max depth limits how deep replies are included`() {
        val onlyRoots = reEndFlattenComments(tree, maxDepth = 0)
        assertEquals(listOf("a", "b"), onlyRoots.map { it.comment.id })

        val twoLevels = reEndFlattenComments(tree, maxDepth = 1)
        assertEquals(listOf("a", "a1", "a2", "b"), twoLevels.map { it.comment.id })
    }

    @Test
    fun `negative max depth still yields the root comments`() {
        val flat = reEndFlattenComments(tree, maxDepth = -4)
        assertEquals(listOf("a", "b"), flat.map { it.comment.id })
        assertTrue(flat.all { it.depth == 0 })
    }

    @Test
    fun `count includes every nested reply`() {
        assertEquals(5, reEndCommentCount(tree))
        assertEquals(0, reEndCommentCount(emptyList()))
    }

    @Test
    fun `indentation grows by level and is smaller on compact widths`() {
        assertEquals(0.dp, reEndCommentIndent(depth = 0, compact = false))
        assertEquals(32.dp, reEndCommentIndent(depth = 1, compact = false))
        assertEquals(64.dp, reEndCommentIndent(depth = 2, compact = false))
        assertEquals(16.dp, reEndCommentIndent(depth = 1, compact = true))
        assertEquals(48.dp, reEndCommentIndent(depth = 3, compact = true))
    }

    @Test
    fun `indentation caps at four visual levels`() {
        assertEquals(96.dp, reEndCommentIndent(depth = 7, compact = false))
        assertEquals(48.dp, reEndCommentIndent(depth = 7, compact = true))
        assertEquals(0.dp, reEndCommentIndent(depth = -2, compact = false))
    }

    @Test
    fun `like label uses the diamond and never goes negative`() {
        assertEquals("◆ 42", reEndCommentLikeLabel(42))
        assertEquals("◆ 0", reEndCommentLikeLabel(-3))
    }

    @Test
    fun `like action label reflects the current state`() {
        assertEquals("Like comment by OPERATOR_7", reEndCommentLikeActionLabel("OPERATOR_7", false))
        assertEquals("Unlike comment by OPERATOR_7", reEndCommentLikeActionLabel("OPERATOR_7", true))
    }
}
