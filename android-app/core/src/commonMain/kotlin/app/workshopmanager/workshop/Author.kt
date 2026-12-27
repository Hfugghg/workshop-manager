package app.workshopmanager.workshop

data class Author(val id: Long, val name: String, val avatarUrl: String?)

/** A game the author has published for; [count] is null until it has been read. */
data class AuthorGame(val appId: Int, val name: String, val count: Int? = null)

/** Each order starts from its natural end: newest and biggest first, names from A. */
enum class AuthorSort(val label: String, val comparator: Comparator<WorkshopItem>) {
    Updated("最近更新", compareByDescending { it.timeUpdated }),
    Created("发布时间", compareByDescending { it.timeCreated }),
    Subscriptions("订阅数", compareByDescending { it.subscriptions }),
    Favorites("收藏数", compareByDescending { it.favorited }),
    Score("评分", compareByDescending { it.score }),
    Size("大小", compareByDescending { it.fileSize }),
    Name("名称", compareBy(String.CASE_INSENSITIVE_ORDER) { it.title });

    fun sort(items: List<WorkshopItem>, reversed: Boolean): List<WorkshopItem> =
        items.sortedWith(if (reversed) comparator.reversed() else comparator)
}

/** What can be read about another account's published items. */
interface WorkshopAuthorRepository {
    suspend fun author(id: Long): Author

    /** The games the author has published for, without counts. */
    suspend fun authorGames(authorId: Long): List<AuthorGame>
    suspend fun authorCount(authorId: Long, appId: Int, hideMature: Boolean, blocked: Set<String>): Int
    suspend fun authorFiles(
        authorId: Long,
        appId: Int,
        page: Int,
        hideMature: Boolean,
        blocked: Set<String>,
    ): WorkshopPage

    /** Which of these items the account is subscribed to. */
    suspend fun subscribedAmong(appId: Int, ids: List<Long>): Set<Long>
}
