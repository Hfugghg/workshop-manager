package app.workshopmanager.workshop

import app.workshopmanager.i18n.t
import app.workshopmanager.steam.SteamSession
import app.workshopmanager.steam.avatarUrl
import app.workshopmanager.steam.text
import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.protobufs.steamclient.SteammessagesPlayerSteamclient.CPlayer_GetPlayerLinkDetails_Request
import `in`.dragonbra.javasteam.rpc.service.Player
import `in`.dragonbra.javasteam.steam.handlers.steamunifiedmessages.SteamUnifiedMessages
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
class WorkshopApi(private val session: SteamSession) : WorkshopBrowseRepository, WorkshopAuthorRepository {
    private val preferences = ContentPreferences(session)

    override suspend fun author(id: Long): Author {
        val player = session.client?.getHandler(SteamUnifiedMessages::class.java)?.createService(Player::class.java)
        check(player != null && session.state.value.online) { t("尚未连接到 Steam") }
        val request = CPlayer_GetPlayerLinkDetails_Request.newBuilder().addSteamids(id).build()
        val response = withTimeout(TIMEOUT_MS) { player.getPlayerLinkDetails(request).toFuture().await() }
        check(response.result == EResult.OK) { t("读取作者资料失败：{0}", response.result.text()) }
        val data = response.body.accountsList.firstOrNull()?.publicData ?: error(t("找不到这个作者"))
        return Author(id, data.personaName, avatarUrl(data.shaDigestAvatar.toByteArray(), ""))
    }

    override suspend fun authorGames(authorId: Long): List<AuthorGame> {
        // App id 0 covers every game; the list of games only comes along with at least one item.
        val request = published(authorId, 0).setNumperpage(1).setReturnApps(true).build()
        val response = call { service -> service.getUserFiles(request).toFuture() }
        check(response.result == EResult.OK) { t("读取作者作品失败：{0}", response.result.text()) }
        return response.body.appsList.map { AuthorGame(it.appid, it.name) }
    }

    override suspend fun authorCount(authorId: Long, appId: Int, hideMature: Boolean, blocked: Set<String>): Int {
        val request = published(authorId, appId).setTotalonly(true)
            .addAllExcludedContentDescriptors(restrictions(hideMature))
            .addAllExcludedtags(blocked)
            .build()
        val response = call { service -> service.getUserFiles(request).toFuture() }
        check(response.result == EResult.OK) { t("读取作者作品失败：{0}", response.result.text()) }
        return response.body.total
    }

    override suspend fun authorFiles(
        authorId: Long,
        appId: Int,
        page: Int,
        hideMature: Boolean,
        blocked: Set<String>,
    ): WorkshopPage {
        val request = published(authorId, appId).apply {
            this.page = page
            numperpage = AUTHOR_PAGE_SIZE
            addAllExcludedContentDescriptors(restrictions(hideMature))
            addAllExcludedtags(blocked)
            returnTags = true
            returnVoteData = true
            returnShortDescription = true
        }.build()
        val response = call { service -> service.getUserFiles(request).toFuture() }
        check(response.result == EResult.OK) { t("读取作者作品失败：{0}", response.result.text()) }
        val body = response.body
        val more = body.publishedfiledetailsCount > 0 && page * AUTHOR_PAGE_SIZE < body.total
        return WorkshopPage(
            browsable(body.publishedfiledetailsList, hideMature),
            body.total,
            if (more) (page + 1).toString() else null,
        )
    }

    private fun published(authorId: Long, appId: Int) = CPublishedFile_GetUserFiles_Request.newBuilder()
        .setSteamid(authorId)
        .setAppid(appId)
        .setType("myfiles")

    override suspend fun subscribedAmong(appId: Int, ids: List<Long>): Set<Long> =
        ids.chunked(VOTE_BATCH).flatMap { batch ->
            val request = CPublishedFile_AreFilesInSubscriptionList_Request.newBuilder()
                .setAppid(appId)
                .addAllPublishedfileids(batch)
                .setListtype(SUBSCRIPTION_LIST)
                .build()
            val response = call { service -> service.areFilesInSubscriptionList(request).toFuture() }
            check(response.result == EResult.OK) { t("读取订阅状态失败：{0}", response.result.text()) }
            response.body.filesList.filter { it.inlist }.map { it.publishedfileid }
        }.toSet()

    override suspend fun query(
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
    ): WorkshopPage {
        val restricted = restrictions(hideMature)
        val excluded = filter.exclude + blocked
        if (source == WorkshopSource.Favorites) {
            return favorites(appId, filter, excluded, sections, cursor, hideMature, restricted)
        }
        val request = CPublishedFile_QueryFiles_Request.newBuilder().apply {
            queryType = source.queryType ?: if (text.isBlank()) sort.queryType else TEXT_SEARCH
            appid = appId
            this.cursor = cursor
            numperpage = PAGE_SIZE
            if (text.isNotBlank()) searchText = text.trim()
            if (queryType == WorkshopSort.Trend.queryType) days = trendDays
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
        check(response.result == EResult.OK) { t("查询失败：{0}", response.result.text()) }
        val body = response.body
        val next = body.nextCursor.takeIf { it.isNotEmpty() && it != cursor && body.publishedfiledetailsCount > 0 }
        return WorkshopPage(browsable(body.publishedfiledetailsList, hideMature), body.total, next)
    }

    /** How many items in the whole workshop carry the tag. */
    override suspend fun tagCount(appId: Int, tag: String): Int =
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
        val request = builder.setQueryType(WorkshopSort.Rated.queryType).setTotalonly(true).build()
        val response = call { service -> service.queryFiles(request).toFuture() }
        check(response.result == EResult.OK) { t("查询失败：{0}", response.result.text()) }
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
    ): WorkshopPage {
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
        check(response.result == EResult.OK) { t("读取收藏失败：{0}", response.result.text()) }
        val body = response.body
        val next = if (page * PAGE_SIZE < body.total) (page + 1).toString() else null
        return WorkshopPage(browsable(body.publishedfiledetailsList, hide), body.total, next)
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
        check(response.result == EResult.OK) { t("读取详情失败：{0}", response.result.text()) }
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
        check(response.result == EResult.OK) { t("读取详情失败：{0}", response.result.text()) }
        val details = response.body.publishedfiledetailsList.firstOrNull { it.result == OK }
            ?: error(t("找不到这个工坊物品"))
        return ContentRef(
            details.consumerAppid, details.hcontentFile, details.fileUrl, details.filename, details.fileSize,
        )
    }

    override suspend fun subscriptions(appId: Int, page: Int): WorkshopPage {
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
        check(response.result == EResult.OK) { t("读取订阅失败：{0}", response.result.text()) }
        val body = response.body
        // Removed or hidden items stay listed so that they can still be unsubscribed.
        val items = body.publishedfiledetailsList.map {
            if (it.result == OK) {
                it.toItem()
            } else {
                WorkshopItem(
                    it.publishedfileid, appId, t("已失效的物品 {0}", it.publishedfileid), "",
                    available = false, timeSubscribed = it.timeSubscribed.toLong(),
                )
            }
        }
        val more = page * PAGE_SIZE < body.total
        return WorkshopPage(items, body.total, if (more) (page + 1).toString() else null)
    }

    suspend fun isSubscribed(appId: Int, itemId: Long): Boolean {
        val request = CPublishedFile_AreFilesInSubscriptionList_Request.newBuilder().apply {
            appid = appId
            addPublishedfileids(itemId)
            listtype = SUBSCRIPTION_LIST
        }.build()
        val response = call { service -> service.areFilesInSubscriptionList(request).toFuture() }
        check(response.result == EResult.OK) { t("读取订阅状态失败：{0}", response.result.text()) }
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
        check(result == EResult.OK) { t("操作失败：{0}", result.text()) }
    }

    suspend fun vote(itemId: Long, up: Boolean) {
        val request = CPublishedFile_Vote_Request.newBuilder().apply {
            publishedfileid = itemId
            voteUp = up
        }.build()
        val result = call { service -> service.vote(request).toFuture() }.result
        check(result == EResult.OK) { t("投票失败：{0}", result.text()) }
    }

    /** The account's votes on the given items: true for up, false for down; unvoted items are absent. */
    override suspend fun votes(ids: List<Long>): Map<Long, Boolean> = ids.chunked(VOTE_BATCH).flatMap { batch ->
        val request = CPublishedFile_GetUserVoteSummary_Request.newBuilder().addAllPublishedfileids(batch).build()
        val response = call { service -> service.getUserVoteSummary(request).toFuture() }
        check(response.result == EResult.OK) { t("读取投票记录失败：{0}", response.result.text()) }
        response.body.summariesList.filter { it.voteFor || it.voteAgainst }.map { it.publishedfileid to it.voteFor }
    }.toMap()

    private suspend fun <T> call(
        block: (`in`.dragonbra.javasteam.rpc.service.PublishedFile) -> java.util.concurrent.CompletableFuture<T>,
    ): T {
        val service = session.publishedFile
        check(service != null && session.state.value.online) { t("尚未连接到 Steam") }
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
        creator = creator,
        timeCreated = timeCreated.toLong(),
    )

    private companion object {
        const val PAGE_SIZE = 30
        const val AUTHOR_PAGE_SIZE = 100
        const val VOTE_BATCH = 100
        const val OK = 1
        const val TEXT_SEARCH = 12
        const val SUBSCRIPTION_LIST = 1
        const val TIMEOUT_MS = 30_000L
    }
}
