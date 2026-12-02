package org.lynway.wms.core.storage

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.lynway.wms.domain.home.FeedEntry
import org.lynway.wms.domain.home.HomeFeedRepository

private val Context.historyDataStore by preferencesDataStore(name = "lynway_wms_history")

class LocalHistoryFeedRepository(
    private val context: Context,
    private val json: Json
) : HomeFeedRepository {

    private val historyKey = stringPreferencesKey("recent_entries_json")

    override val feedFlow: Flow<List<FeedEntry>> = context.historyDataStore.data.map { prefs ->
        val raw = prefs[historyKey].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<FeedEntry>>(raw) }.getOrDefault(emptyList())
        }
    }

    override suspend fun recordEntry(entry: FeedEntry) {
        context.historyDataStore.edit { prefs ->
            val current = prefs[historyKey]
                ?.let { runCatching { json.decodeFromString<List<FeedEntry>>(it) }.getOrNull() }
                .orEmpty()
            val updated = (listOf(entry) + current.filterNot { it.id == entry.id }).take(30)
            prefs[historyKey] = json.encodeToString(updated)
        }
    }

    override suspend fun clear() {
        context.historyDataStore.edit { it.remove(historyKey) }
    }
}
