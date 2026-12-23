package com.omnislate.app.data.persistence

import com.omnislate.app.platform.PlatformFileStorage
import com.omnislate.app.platform.currentEpochMillis
import com.omnislate.app.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
data class LocalFriendProfile(
    val friendCode: String,
    val displayName: String
)

@Serializable
enum class FriendRelationStatus {
    CONFIRMED,
    SENT,
    INCOMING_REQUEST
}

@Serializable
data class SavedFriend(
    val friendCode: String,
    val displayName: String,
    val lastKnownLanIp: String? = null,
    val addedTimestamp: Long = currentEpochMillis(),
    val status: FriendRelationStatus = FriendRelationStatus.CONFIRMED
)

class FriendsRepository(private val storage: PlatformFileStorage) {

    private val profilePath = "multiplayer/local_profile.json"
    private val friendsPath = "multiplayer/saved_friends.json"

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun sortFriends(list: List<SavedFriend>): List<SavedFriend> {
        return list.sortedWith(
            compareBy<SavedFriend> {
                when (it.status) {
                    FriendRelationStatus.INCOMING_REQUEST -> 0
                    FriendRelationStatus.CONFIRMED -> 1
                    FriendRelationStatus.SENT -> 2
                }
            }.thenBy { it.displayName.lowercase() }
        )
    }

    suspend fun getOrCreateLocalProfile(defaultName: String = "Player"): LocalFriendProfile =
        withContext(ioDispatcher) {
            storage.readText(profilePath)?.let { raw ->
                runCatching {
                    json.decodeFromString(LocalFriendProfile.serializer(), raw)
                }.getOrNull()?.takeIf { it.friendCode.length >= 4 }?.let { return@withContext it }
            }
            val generated = LocalFriendProfile(
                friendCode = generateFriendCode(),
                displayName = defaultName
            )
            saveLocalProfile(generated)
            generated
        }

    suspend fun saveLocalProfile(profile: LocalFriendProfile) = withContext(ioDispatcher) {
        val normalized = profile.copy(
            friendCode = normalizeFriendCode(profile.friendCode),
            displayName = profile.displayName.trim().ifEmpty { "Player" }
        )
        storage.writeText(profilePath, json.encodeToString(LocalFriendProfile.serializer(), normalized))
    }

    suspend fun listFriends(): List<SavedFriend> = withContext(ioDispatcher) {
        val raw = storage.readText(friendsPath) ?: return@withContext emptyList()
        val decoded = runCatching {
            json.decodeFromString(ListSerializer(SavedFriend.serializer()), raw)
        }.getOrDefault(emptyList())
        sortFriends(decoded)
    }

    suspend fun addOrUpdateFriend(
        friendCode: String,
        displayName: String,
        lastKnownLanIp: String? = null,
        status: FriendRelationStatus? = null
    ): List<SavedFriend> = withContext(ioDispatcher) {
        val code = normalizeFriendCode(friendCode)
        if (code.length < 4) return@withContext listFriends()

        val current = listFriends().toMutableList()
        val existingIdx = current.indexOfFirst { it.friendCode.equals(code, ignoreCase = true) }
        if (existingIdx >= 0) {
            val prev = current[existingIdx]
            current[existingIdx] = prev.copy(
                friendCode = code,
                displayName = pickBetterDisplayName(
                    existing = prev.displayName,
                    incoming = displayName,
                    fallback = prev.displayName
                ),
                lastKnownLanIp = lastKnownLanIp ?: prev.lastKnownLanIp,
                status = status ?: prev.status
            )
        } else {
            current.add(
                SavedFriend(
                    friendCode = code,
                    displayName = displayName.trim().ifEmpty { "Friend $code" },
                    lastKnownLanIp = lastKnownLanIp,
                    status = status ?: FriendRelationStatus.CONFIRMED
                )
            )
        }
        val sorted = sortFriends(current)
        storage.writeText(friendsPath, json.encodeToString(ListSerializer(SavedFriend.serializer()), sorted))
        sorted
    }

    /**
     * Updates displayName / LAN IP only if the friend is already in our saved list.
     * Prevents passive LAN or presence packets from auto-adding strangers without a request.
     */
    suspend fun updateExistingFriendProfile(
        friendCode: String,
        displayName: String,
        lastKnownLanIp: String? = null
    ): List<SavedFriend> = withContext(ioDispatcher) {
        val code = normalizeFriendCode(friendCode)
        val current = listFriends().toMutableList()
        val existingIdx = current.indexOfFirst { it.friendCode.equals(code, ignoreCase = true) }
        if (existingIdx < 0) return@withContext current

        val prev = current[existingIdx]
        val updatedName = pickBetterDisplayName(
            existing = prev.displayName,
            incoming = displayName,
            fallback = prev.displayName
        )
        current[existingIdx] = prev.copy(
            displayName = updatedName,
            lastKnownLanIp = lastKnownLanIp ?: prev.lastKnownLanIp
        )
        val sorted = sortFriends(current)
        storage.writeText(friendsPath, json.encodeToString(ListSerializer(SavedFriend.serializer()), sorted))
        sorted
    }

    /**
     * Handles an incoming friend request from a peer.
     * If we had already sent them a request (`SENT`) or already confirmed them (`CONFIRMED`),
     * automatically upgrades to `CONFIRMED` and returns `autoAccepted = true`.
     * Otherwise stores as `INCOMING_REQUEST` and returns `autoAccepted = false`.
     */
    suspend fun receiveIncomingFriendRequest(
        friendCode: String,
        displayName: String,
        lastKnownLanIp: String? = null
    ): Pair<List<SavedFriend>, Boolean> = withContext(ioDispatcher) {
        val code = normalizeFriendCode(friendCode)
        if (code.length < 4) return@withContext listFriends() to false

        val current = listFriends().toMutableList()
        val existingIdx = current.indexOfFirst { it.friendCode.equals(code, ignoreCase = true) }
        val autoAccepted: Boolean
        if (existingIdx >= 0) {
            val prev = current[existingIdx]
            autoAccepted = prev.status == FriendRelationStatus.CONFIRMED ||
                prev.status == FriendRelationStatus.SENT
            val nextStatus = if (autoAccepted) {
                FriendRelationStatus.CONFIRMED
            } else {
                FriendRelationStatus.INCOMING_REQUEST
            }
            current[existingIdx] = prev.copy(
                friendCode = code,
                displayName = pickBetterDisplayName(
                    existing = prev.displayName,
                    incoming = displayName,
                    fallback = prev.displayName
                ),
                lastKnownLanIp = lastKnownLanIp ?: prev.lastKnownLanIp,
                status = nextStatus
            )
        } else {
            autoAccepted = false
            current.add(
                SavedFriend(
                    friendCode = code,
                    displayName = displayName.trim().ifEmpty { "Player ($code)" },
                    lastKnownLanIp = lastKnownLanIp,
                    status = FriendRelationStatus.INCOMING_REQUEST
                )
            )
        }
        val sorted = sortFriends(current)
        storage.writeText(friendsPath, json.encodeToString(ListSerializer(SavedFriend.serializer()), sorted))
        sorted to autoAccepted
    }

    suspend fun confirmFriend(
        friendCode: String,
        displayName: String? = null,
        lastKnownLanIp: String? = null
    ): List<SavedFriend> = withContext(ioDispatcher) {
        val code = normalizeFriendCode(friendCode)
        val current = listFriends().toMutableList()
        val existingIdx = current.indexOfFirst { it.friendCode.equals(code, ignoreCase = true) }
        if (existingIdx >= 0) {
            val prev = current[existingIdx]
            current[existingIdx] = prev.copy(
                displayName = pickBetterDisplayName(
                    existing = prev.displayName,
                    incoming = displayName,
                    fallback = prev.displayName
                ),
                lastKnownLanIp = lastKnownLanIp ?: prev.lastKnownLanIp,
                status = FriendRelationStatus.CONFIRMED
            )
        } else if (code.length >= 4) {
            current.add(
                SavedFriend(
                    friendCode = code,
                    displayName = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Player ($code)",
                    lastKnownLanIp = lastKnownLanIp,
                    status = FriendRelationStatus.CONFIRMED
                )
            )
        }
        val sorted = sortFriends(current)
        storage.writeText(friendsPath, json.encodeToString(ListSerializer(SavedFriend.serializer()), sorted))
        sorted
    }

    suspend fun removeFriend(friendCode: String): List<SavedFriend> = withContext(ioDispatcher) {
        val code = normalizeFriendCode(friendCode)
        val updated = listFriends().filterNot { it.friendCode.equals(code, ignoreCase = true) }
        storage.writeText(friendsPath, json.encodeToString(ListSerializer(SavedFriend.serializer()), updated))
        updated
    }

    companion object {
        private const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

        fun normalizeFriendCode(raw: String): String {
            return raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(8)
        }

        fun generateFriendCode(): String {
            return buildString(6) {
                repeat(6) {
                    append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
                }
            }
        }

        fun isPlaceholderDisplayName(name: String?): Boolean {
            val trimmed = name?.trim().orEmpty()
            if (trimmed.isEmpty()) return true
            if (trimmed.equals("Player", ignoreCase = true)) return true
            if (trimmed.equals("Player 1", ignoreCase = true)) return true
            if (trimmed.startsWith("Player (", ignoreCase = true)) return true
            if (trimmed.startsWith("Friend ", ignoreCase = true)) return true
            return false
        }

        /**
         * Picks the best display name without ever letting a default placeholder
         * ("Player", "Player 1", "Player (CODE)", "Friend CODE") overwrite a real saved name.
         */
        fun pickBetterDisplayName(
            existing: String?,
            incoming: String?,
            fallback: String
        ): String {
            val cleanIncoming = incoming?.trim().orEmpty()
            val cleanExisting = existing?.trim().orEmpty()
            if (!isPlaceholderDisplayName(cleanIncoming)) return cleanIncoming
            if (!isPlaceholderDisplayName(cleanExisting)) return cleanExisting
            if (cleanIncoming.isNotEmpty()) return cleanIncoming
            if (cleanExisting.isNotEmpty()) return cleanExisting
            return fallback
        }
    }
}
