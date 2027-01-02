package io.github.monkeyddavid09.trackit.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Live Trakt comments (alpha13). Real comments only — users, avatars,
 * dates, likes, replies, spoiler flags — fetched from Trakt with the
 * production login; post / reply / like / edit / delete write back to
 * Trakt. Nothing is faked: a failed fetch shows an honest error with
 * retry, and the count comes from Trakt pagination headers.
 */
data class TraktComment(
    val id: Long,
    val parentId: Long = 0,
    val comment: String = "",
    val spoiler: Boolean = false,
    val review: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val likes: Int = 0,
    val replies: Int = 0,
    val userRating: Int = 0,
    val username: String = "",
    val name: String = "",
    val avatar: String? = null,
    val vip: Boolean = false,
)

fun parseComment(o: JsonObject): TraktComment? {
    val id = o.l("id").takeIf { it > 0 } ?: return null
    val user = o.o("user")
    return TraktComment(
        id = id,
        parentId = o.l("parent_id"),
        comment = o.s("comment") ?: "",
        spoiler = o.get("spoiler")?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asBoolean }.getOrNull() } ?: false,
        review = o.get("review")?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asBoolean }.getOrNull() } ?: false,
        createdAt = o.s("created_at"),
        updatedAt = o.s("updated_at"),
        likes = o.i("likes"),
        replies = o.i("replies"),
        userRating = o.i("user_rating"),
        username = user.s("username") ?: "",
        name = user.s("name") ?: "",
        avatar = user.o("images").o("avatar").s("full")?.let { imgUrl(it) }
            ?: parseImages(user, "avatar"),
        vip = user?.get("vip")?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asBoolean }.getOrNull() } ?: false,
    )
}

data class CommentsPage(
    val comments: List<TraktComment> = emptyList(),
    val total: Int = 0,          // X-Pagination-Item-Count when present
    val page: Int = 1,
    val pageCount: Int = 1,
    val ok: Boolean = false,
)

object CommentsApi {
    // Trakt sort values for comment lists.
    const val SORT_NEWEST = "newest"
    const val SORT_LIKES = "likes"
    const val SORT_OLDEST = "oldest"
    const val SORT_REPLIES = "replies"

    private fun kind(item: MediaItem) = if (item.isShow) "shows" else "movies"

    suspend fun fetch(
        store: Store, item: MediaItem, sort: String, page: Int = 1, limit: Int = 30,
    ): CommentsPage {
        val res = store.trakt.request(
            "GET",
            "/${kind(item)}/${item.traktId}/comments/$sort" +
                "?extended=full&page=$page&limit=$limit",
        )
        val arr = res.body as? JsonArray
        if (res.code !in 200..299 || arr == null) {
            return CommentsPage(ok = false, page = page)
        }
        val comments = arr.mapNotNull { (it as? JsonObject)?.let(::parseComment) }
        val total = res.headers.entries
            .firstOrNull { it.key.equals("X-Pagination-Item-Count", true) }
            ?.value?.toIntOrNull() ?: comments.size
        val pageCount = res.headers.entries
            .firstOrNull { it.key.equals("X-Pagination-Page-Count", true) }
            ?.value?.toIntOrNull() ?: 1
        return CommentsPage(comments, total, page, pageCount, ok = true)
    }

    suspend fun fetchReplies(
        store: Store, commentId: Long, sort: String = SORT_OLDEST,
    ): CommentsPage {
        val res = store.trakt.request(
            "GET", "/comments/$commentId/replies?extended=full&limit=100",
        )
        val arr = res.body as? JsonArray
        if (res.code !in 200..299 || arr == null) return CommentsPage(ok = false)
        val comments = arr.mapNotNull { (it as? JsonObject)?.let(::parseComment) }
        return CommentsPage(comments, comments.size, 1, 1, ok = true)
    }

    /** Post a top-level comment on the title. Returns created comment. */
    suspend fun post(
        store: Store, item: MediaItem, text: String, spoiler: Boolean,
    ): TraktComment? {
        val body = JsonObject().apply {
            addProperty("comment", text)
            addProperty("spoiler", spoiler)
            add(if (item.isShow) "show" else "movie", JsonObject().apply {
                add("ids", JsonObject().apply { addProperty("trakt", item.traktId) })
            })
        }
        val res = store.trakt.post("/comments", body)
        if (res.code !in 200..299) return null
        return (res.body as? JsonObject)?.let(::parseComment)
    }

    suspend fun reply(
        store: Store, commentId: Long, text: String, spoiler: Boolean,
    ): TraktComment? {
        val body = JsonObject().apply {
            addProperty("comment", text)
            addProperty("spoiler", spoiler)
        }
        val res = store.trakt.post("/comments/$commentId/replies", body)
        if (res.code !in 200..299) return null
        return (res.body as? JsonObject)?.let(::parseComment)
    }

    suspend fun edit(
        store: Store, commentId: Long, text: String, spoiler: Boolean,
    ): Boolean {
        val body = JsonObject().apply {
            addProperty("comment", text)
            addProperty("spoiler", spoiler)
        }
        return store.trakt.request("PUT", "/comments/$commentId", body)
            .code in 200..299
    }

    suspend fun delete(store: Store, commentId: Long): Boolean =
        store.trakt.request("DELETE", "/comments/$commentId").code in 200..299

    suspend fun setLike(store: Store, commentId: Long, like: Boolean): Boolean =
        store.trakt.request(
            if (like) "POST" else "DELETE", "/comments/$commentId/like",
        ).code in 200..299
}
