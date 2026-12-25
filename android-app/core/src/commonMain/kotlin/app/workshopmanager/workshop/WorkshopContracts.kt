package app.workshopmanager.workshop

enum class WorkshopSort(val label: String, val queryType: Int) {
    Trend("热门", 3),
    Newest("最新", 1),
    Subscribed("最多订阅", 9),
    Rated("评分最高", 0),
    VotedUp("最多赞同", 11),
    Updated("最近更新", 21),
}

enum class WorkshopSource(val label: String, val queryType: Int?) {
    Everyone("全部", null),
    Favorites("我的收藏", null),
    FriendFavorites("好友收藏", 4),
    FriendCreations("好友创建", 5),
    FollowedCreations("已关注用户创建", 7),
}

data class WorkshopPage(val items: List<WorkshopItem>, val total: Int, val nextCursor: String?)

interface WorkshopBrowseRepository {
    suspend fun query(
        appId: Int,
        source: WorkshopSource,
        sort: WorkshopSort,
        trendDays: Int,
        text: String,
        filter: TagFilter,
        sections: List<TagGroup>,
        cursor: String,
        hideMature: Boolean,
        blocked: Set<String>,
    ): WorkshopPage

    suspend fun tagCount(appId: Int, tag: String): Int
    suspend fun subscriptions(appId: Int, page: Int): WorkshopPage
    suspend fun votes(ids: List<Long>): Map<Long, Boolean>
}

interface WorkshopTagCatalog {
    suspend fun load(appId: Int): List<TagGroup>
    suspend fun unused(appId: Int, tags: List<String>, count: suspend (String) -> Int): Set<String>
}
