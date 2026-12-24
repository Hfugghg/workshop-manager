package app.workshopmanager.workshop

import app.workshopmanager.steam.SteamSession
import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.protobufs.steamclient.EnumsProductinfo.EContentDescriptorID
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_AreFilesInSubscriptionList_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_GetDetails_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_GetUserFiles_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_GetUserVoteSummary_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_QueryFiles_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_Subscribe_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_Unsubscribe_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.CPublishedFile_Vote_Request
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPublishedfileSteamclient.PublishedFileDetails
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeout

/** Workshop queries and account actions over the logged-on CM connection. */
class WorkshopApi(private val session: SteamSession) {
    private val preferences = ContentPreferences(session)
    /** `queryType` values come from Steam's EPublishedFileQueryType. */
    enum class Sort(val label: String, val queryType: Int) {
        Trend("热门", 3),
        Newest("最新", 1),
        Subscribed("最多订阅", 9),
        Rated("评分最高", 0),
        VotedUp("最多赞同", 11),
        Updated("最近更新", 21),
    }

    /** Whose items to browse. A null `queryType` means the account's own list rather than a workshop query. */
    enum class Source(val label: String, val queryType: Int?) {
        Everyone("全部", null),
        Favorites("我的收藏", null),
        FriendFavorites("好友收藏", 4),
        FriendCreations("好友创建", 5),
        FollowedCreations("已关注用户创建", 7),
    }

    data class Page(val items: List<WorkshopItem>, val total: Int, val nextCursor: String?)

    suspend fun query(
        appId: Int,
        source: Source,
        sort: Sort,
        trendDays: Int,
        text: String,
        filter: TagFilter,
        sections: List<TagGroup>,
        cursor: String,
        hideMature: Boolean,
        blocked: Set<String>,
    ): Page {
        val restricted = restrictions(hideMature)
        val excluded = filter.exclude + blocked
        if (source == Source.Favorites) {
            return favorites(appId, filter, excluded, sections, cursor, hideMature, restricted)
        }
        val request = CPublishedFile_QueryFiles_Request.newBuilder().apply {
            queryType = source.queryType ?: if (text.isBlank()) sort.queryType else TEXT_SEARCH
            appid = appId
            this.cursor = cursor
            numperpage = PAGE_SIZE
            if (text.isNotBlank()) searchText = text.trim()
            if (queryType == Sort.Trend.queryType) days = trendDays
            filter.includeGroups(sections).forEach { tags ->
                addTaggroups(CPublishedFile_QueryFiles_Request.TagGroup.newBuilder().addAllTags(tags))
            }
            excluded.forEach { addExcludedtags(it) }
            addAllExcludedContentDescriptors(restricted)
            returnDetails = true
            returnTags = true
            returnVoteData = true
            returnShortDescription = true
        }.build()
        val response = call { service -> service.queryFiles(request).toFuture() }
        check(response.result == EResult.OK) { "查询失败：${response.result}" }
        val body = response.body
        val next = body.nextCursor.takeIf { it.isNotEmpty() && it != cursor && body.publishedfiledetailsCount > 0 }
        return Page(browsable(body.publishedfiledetailsList, hideMature), body.total, next)
    }

    /** How many items in the whole workshop carry the tag. */
    suspend fun tagCount(appId: Int, tag: String): Int =
        total(CPublishedFile_QueryFiles_Request.newBuilder().setAppid(appId).addRequiredtags(tag))

    /** How many of a game's items the account gets to see under its content preferences. */
    suspend fun itemCount(appId: Int, hideMature: Boolean): Int = total(
        CPublishedFile_QueryFiles_Request.newBuilder().setAppid(appId)
            .addAllExcludedContentDescriptors(restrictions(hideMature)),
    )

    private suspend fun restrictions(hideMature: Boolean): List<EContentDescriptorID> {
        val chosen = preferences.excluded()
        return if (hideMature) (chosen + ContentPreferences.SEXUAL).distinct() else chosen
    }

    private suspend fun total(builder: CPublishedFile_QueryFiles_Request.Builder): Int {
        val request = builder.setQueryType(Sort.Rated.queryType).setTotalonly(true).build()
        val response = call { service -> service.queryFiles(request).toFuture() }
        check(response.result == EResult.OK) { "查询失败：${response.result}" }
        return response.body.total
    }

    /** The account's favourites are a user file list, paged by number instead of by cursor. */
    private suspend fun favorites(
        appId: Int,
        filter: TagFilter,
        excluded: Set<String>,
        sections: List<TagGroup>,
        cursor: String,
        hide: Boolean,
        restricted: List<EContentDescriptorID>,
    ): Page {
        val page = cursor.toIntOrNull() ?: 1
        val request = CPublishedFile_GetUserFiles_Request.newBuilder().apply {
            steamid = session.state.value.steamId
            appid = appId
            this.page = page
            numperpage = PAGE_SIZE
            type = "myfavorites"
            filter.includeGroups(sections).forEach { tags ->
                addTaggroups(CPublishedFile_GetUserFiles_Request.TagGroup.newBuilder().addAllTags(tags))
            }
            excluded.forEach { addExcludedtags(it) }
            addAllExcludedContentDescriptors(restricted)
            returnTags = true
            returnVoteData = true
            returnShortDescription = true
        }.build()
        val response = call { service -> service.getUserFiles(request).toFuture() }
        check(response.result == EResult.OK) { "读取收藏失败：${response.result}" }
        val body = response.body
        val next = if (page * PAGE_SIZE < body.total) (page + 1).toString() else null
        return Page(browsable(body.publishedfiledetailsList, hide), body.total, next)
    }

    private fun browsable(details: List<PublishedFileDetails>, hide: Boolean) = details
        .filter { it.result == OK && !(hide && it.maybeInappropriateSex) }
        .map { it.toItem() }

    suspend fun details(ids: List<Long>): List<WorkshopItem> {
        if (ids.isEmpty()) return emptyList()
        val request = CPublishedFile_GetDetails_Request.newBuilder().apply {
            ids.forEach { addPublishedfileids(it) }
            includetags = true
            includevotes = true
            includeadditionalpreviews = true
            stripDescriptionBbcode = true
        }.build()
        val response = call { service -> service.getDetails(request).toFuture() }
        check(response.result == EResult.OK) { "读取详情失败：${response.result}" }
        return response.body.publishedfiledetailsList.filter { it.result == OK }.map { it.toItem() }
    }

    /** Where an item's files live: a depot manifest, or a single URL for older items. */
    data class ContentRef(
        val appId: Int,
        val manifestId: Long,
        val fileUrl: String,
        val fileName: String,
        val fileSize: Long,
    )

    suspend fun contentRef(itemId: Long): ContentRef {
        val request = CPublishedFile_GetDetails_Request.newBuilder().addPublishedfileids(itemId).build()
        val response = call { service -> service.getDetails(request).toFuture() }
        check(response.result == EResult.OK) { "读取详情失败：${response.result}" }
        val details = response.body.publishedfiledetailsList.firstOrNull { it.result == OK }
            ?: error("找不到这个工坊物品")
        return ContentRef(
            details.consumerAppid, details.hcontentFile, details.fileUrl, details.filename, details.fileSize,
        )
    }

    suspend fun subscriptions(appId: Int, page: Int): Page {
        val request = CPublishedFile_GetUserFiles_Request.newBuilder().apply {
            steamid = session.state.value.steamId
            appid = appId
            this.page = page
            numperpage = PAGE_SIZE
            type = "mysubscriptions"
            returnTags = true
            returnVoteData = true
            returnShortDescription = true
        }.build()
        val response = call { service -> service.getUserFiles(request).toFuture() }
        check(response.result == EResult.OK) { "读取订阅失败：${response.result}" }
        val body = response.body
        // Removed or hidden items stay listed so that they can still be unsubscribed.
        val items = body.publishedfiledetailsList.map {
            if (it.result == OK) {
                it.toItem()
            } else {
                WorkshopItem(
                    it.publishedfileid, appId, "已失效的物品 ${it.publishedfileid}", "",
                    available = false, timeSubscribed = it.timeSubscribed.toLong(),
                )
            }
        }
        val more = page * PAGE_SIZE < body.total
        return Page(items, body.total, if (more) (page + 1).toString() else null)
    }

    suspend fun isSubscribed(appId: Int, itemId: Long): Boolean {
        val request = CPublishedFile_AreFilesInSubscriptionList_Request.newBuilder().apply {
            appid = appId
            addPublishedfileids(itemId)
            listtype = SUBSCRIPTION_LIST
        }.build()
        val response = call { service -> service.areFilesInSubscriptionList(request).toFuture() }
        check(response.result == EResult.OK) { "读取订阅状态失败：${response.result}" }
        return response.body.filesList.any { it.publishedfileid == itemId && it.inlist }
    }

    suspend fun setSubscribed(appId: Int, itemId: Long, subscribed: Boolean) {
        val result = if (subscribed) {
            val request = CPublishedFile_Subscribe_Request.newBuilder().apply {
                publishedfileid = itemId
                appid = appId
                listType = SUBSCRIPTION_LIST
                notifyClient = true
            }.build()
            call { service -> service.subscribe(request).toFuture() }.result
        } else {
            val request = CPublishedFile_Unsubscribe_Request.newBuilder().apply {
                publishedfileid = itemId
                appid = appId
                listType = SUBSCRIPTION_LIST
                notifyClient = true
            }.build()
            call { service -> service.unsubscribe(request).toFuture() }.result
        }
        check(result == EResult.OK) { "操作失败：$result" }
    }

    suspend fun vote(itemId: Long, up: Boolean) {
        val request = CPublishedFile_Vote_Request.newBuilder().apply {
            publishedfileid = itemId
            voteUp = up
        }.build()
        val result = call { service -> service.vote(request).toFuture() }.result
        check(result == EResult.OK) { "投票失败：$result" }
    }

    /** The account's votes on the given items: true for up, false for down; unvoted items are absent. */
    suspend fun votes(ids: List<Long>): Map<Long, Boolean> = ids.chunked(VOTE_BATCH).flatMap { batch ->
        val request = CPublishedFile_GetUserVoteSummary_Request.newBuilder().addAllPublishedfileids(batch).build()
        val response = call { service -> service.getUserVoteSummary(request).toFuture() }
        check(response.result == EResult.OK) { "读取投票记录失败：${response.result}" }
        response.body.summariesList.filter { it.voteFor || it.voteAgainst }.map { it.publishedfileid to it.voteFor }
    }.toMap()

    private suspend fun <T> call(
        block: (`in`.dragonbra.javasteam.rpc.service.PublishedFile) -> java.util.concurrent.CompletableFuture<T>,
    ): T {
        val service = session.publishedFile
        check(service != null && session.state.value.online) { "尚未连接到 Steam" }
        return withTimeout(TIMEOUT_MS) { block(service).await() }
    }

    private fun PublishedFileDetails.toItem() = WorkshopItem(
        id = publishedfileid,
        appId = consumerAppid,
        title = title.ifBlank { publishedfileid.toString() },
        previewUrl = previewUrl,
        description = fileDescription.ifBlank { shortDescription },
        fileSize = fileSize,
        subscriptions = subscriptions,
        favorited = favorited,
        views = views,
        timeUpdated = timeUpdated.toLong(),
        timeSubscribed = timeSubscribed.toLong(),
        score = if (hasVoteData()) voteData.score else 0f,
        tags = tagsList.map { it.tag },
        screenshots = previewsList.filter { it.url.isNotEmpty() && it.previewType == 0 }
            .sortedBy { it.sortorder }.map { it.url },
    )

    private companion object {
        const val PAGE_SIZE = 30
        const val VOTE_BATCH = 100
        const val OK = 1
        const val TEXT_SEARCH = 12
        const val SUBSCRIPTION_LIST = 1
        const val TIMEOUT_MS = 30_000L
    }
}
