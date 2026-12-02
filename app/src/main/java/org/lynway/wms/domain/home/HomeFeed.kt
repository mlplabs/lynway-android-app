package org.lynway.wms.domain.home

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
enum class EntityType {
    ITEM, CONTAINER, CELL
}

@Serializable
data class FeedEntry(
    val id: String,          // уникальный ключ, например "ITEM:42"
    val entityType: EntityType,
    val entityId: Int,
    val title: String,
    val subtitle: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

interface HomeFeedRepository {
    val feedFlow: Flow<List<FeedEntry>>
    suspend fun recordEntry(entry: FeedEntry)
    suspend fun clear()
}
