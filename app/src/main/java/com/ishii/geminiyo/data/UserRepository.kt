package com.ishii.geminiyo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gemini_yo_prefs")

class UserRepository(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val TOPIC_ID = stringPreferencesKey("topic_id")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val FRIENDS_JSON = stringPreferencesKey("friends_json")
        val LAST_SEEN_TS = longPreferencesKey("last_seen_ts")
        val SEEN_IDS_JSON = stringPreferencesKey("seen_ids_json")
    }

    val userProfileFlow: Flow<UserProfile> = context.dataStore.data.map { prefs ->
        UserProfile(
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            topicId = prefs[Keys.TOPIC_ID].orEmpty(),
            hasCompletedSetup = prefs[Keys.SETUP_COMPLETED] == true &&
                !prefs[Keys.DISPLAY_NAME].isNullOrBlank() &&
                !prefs[Keys.TOPIC_ID].isNullOrBlank()
        )
    }

    val friendsFlow: Flow<List<Friend>> = context.dataStore.data.map { prefs ->
        parseFriends(prefs[Keys.FRIENDS_JSON].orEmpty())
    }

    suspend fun ensureTopicId(): String {
        var topicId = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.TOPIC_ID]
            if (existing.isNullOrBlank()) {
                topicId = TopicIdGenerator.generate()
                prefs[Keys.TOPIC_ID] = topicId
            } else {
                topicId = existing
            }
        }
        return topicId
    }

    suspend fun getTopicIdOrNull(): String? {
        return context.dataStore.data.first()[Keys.TOPIC_ID]?.takeIf { it.isNotBlank() }
    }

    suspend fun saveDisplayName(name: String, markSetupComplete: Boolean = true) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        context.dataStore.edit { prefs ->
            if (prefs[Keys.TOPIC_ID].isNullOrBlank()) {
                prefs[Keys.TOPIC_ID] = TopicIdGenerator.generate()
            }
            prefs[Keys.DISPLAY_NAME] = cleaned
            if (markSetupComplete) {
                prefs[Keys.SETUP_COMPLETED] = true
            }
        }
    }

    suspend fun addOrUpdateFriend(name: String, topicId: String): AddFriendResult {
        val cleanName = name.trim()
        val cleanTopic = topicId.trim()
        if (cleanName.isEmpty() || cleanTopic.length < 8) {
            return AddFriendResult.Invalid
        }

        val myTopicId = ensureTopicId()
        if (cleanTopic == myTopicId) {
            return AddFriendResult.SelfNotAllowed
        }

        var result: AddFriendResult = AddFriendResult.Invalid
        context.dataStore.edit { prefs ->
            val current = parseFriends(prefs[Keys.FRIENDS_JSON].orEmpty()).toMutableList()
            val existingIndex = current.indexOfFirst { it.topicId == cleanTopic }
            if (existingIndex >= 0) {
                val updated = current[existingIndex].copy(name = cleanName)
                current[existingIndex] = updated
                result = AddFriendResult.Updated(updated)
            } else {
                val nextColor = current.size % 6
                val added = Friend(
                    name = cleanName,
                    topicId = cleanTopic,
                    colorIndex = nextColor,
                    addedAt = System.currentTimeMillis()
                )
                current.add(added)
                result = AddFriendResult.Added(added)
            }
            prefs[Keys.FRIENDS_JSON] = serializeFriends(current)
        }
        return result
    }

    suspend fun renameFriend(topicId: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = parseFriends(prefs[Keys.FRIENDS_JSON].orEmpty()).map { friend ->
                if (friend.topicId == topicId) friend.copy(name = cleaned) else friend
            }
            prefs[Keys.FRIENDS_JSON] = serializeFriends(current)
        }
    }

    suspend fun removeFriend(topicId: String) {
        context.dataStore.edit { prefs ->
            val current = parseFriends(prefs[Keys.FRIENDS_JSON].orEmpty())
                .filterNot { it.topicId == topicId }
            prefs[Keys.FRIENDS_JSON] = serializeFriends(current)
        }
    }

    suspend fun getLastSeenTimestamp(): Long? {
        return context.dataStore.data.first()[Keys.LAST_SEEN_TS]?.takeIf { it > 0L }
    }

    /**
     * Records a received message ID and timestamp.
     * Returns true if this message has not been seen before, false if it is a duplicate.
     */
    suspend fun markMessageSeen(messageId: String, timestampSec: Long): Boolean {
        var isNew = false
        context.dataStore.edit { prefs ->
            val seenList = parseStringList(prefs[Keys.SEEN_IDS_JSON].orEmpty()).toMutableList()
            if (!seenList.contains(messageId)) {
                isNew = true
                seenList.add(messageId)
                while (seenList.size > MAX_SEEN_IDS) {
                    seenList.removeAt(0)
                }
                prefs[Keys.SEEN_IDS_JSON] = serializeStringList(seenList)
            }
            val currentTs = prefs[Keys.LAST_SEEN_TS] ?: 0L
            if (timestampSec > currentTs) {
                prefs[Keys.LAST_SEEN_TS] = timestampSec
            }
        }
        return isNew
    }

    private fun parseFriends(json: String): List<Friend> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val obj = array.getJSONObject(index)
                Friend(
                    name = obj.optString("name"),
                    topicId = obj.optString("topicId"),
                    colorIndex = obj.optInt("colorIndex", index % 6),
                    addedAt = obj.optLong("addedAt", 0L)
                )
            }.filter { it.name.isNotBlank() && it.topicId.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun serializeFriends(friends: List<Friend>): String {
        val array = JSONArray()
        friends.forEach { friend ->
            array.put(
                JSONObject().apply {
                    put("name", friend.name)
                    put("topicId", friend.topicId)
                    put("colorIndex", friend.colorIndex)
                    put("addedAt", friend.addedAt)
                }
            )
        }
        return array.toString()
    }

    private fun parseStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { array.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun serializeStringList(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    companion object {
        private const val MAX_SEEN_IDS = 100
    }
}
