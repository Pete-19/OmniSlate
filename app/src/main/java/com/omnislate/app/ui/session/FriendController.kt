package com.omnislate.app.ui.session

import com.omnislate.app.data.network.WebRtcMultiplayerManager
import com.omnislate.app.data.persistence.FriendRelationStatus
import com.omnislate.app.data.persistence.FriendsRepository
import com.omnislate.app.data.persistence.LocalFriendProfile
import com.omnislate.app.data.persistence.SavedFriend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class FriendController(
    private val scope: CoroutineScope,
    private val friendsRepository: FriendsRepository,
    private val multiplayerManager: WebRtcMultiplayerManager,
    private val onProfileChanged: suspend () -> Unit
) {
    private val _savedFriends = MutableStateFlow<List<SavedFriend>>(emptyList())
    val savedFriends: StateFlow<List<SavedFriend>> = _savedFriends.asStateFlow()

    private val _localPlayerDisplayName = MutableStateFlow("Player 1")
    val localPlayerDisplayName: StateFlow<String> = _localPlayerDisplayName.asStateFlow()

    fun initializeFriendsSystem() {
        scope.launch {
            val profile = friendsRepository.getOrCreateLocalProfile(defaultName = "Player 1")
            val friends = friendsRepository.listFriends()
            _localPlayerDisplayName.value = profile.displayName
            _savedFriends.value = friends
            multiplayerManager.initializeFriendIdentity(
                friendCode = profile.friendCode,
                displayName = profile.displayName,
                savedFriends = friends
            )
        }
    }

    fun onLocalPlayerDisplayNameChange(newName: String) {
        _localPlayerDisplayName.value = newName
        scope.launch {
            val code = multiplayerManager.localFriendCode.value
            if (code.isNotEmpty()) {
                friendsRepository.saveLocalProfile(
                    LocalFriendProfile(friendCode = code, displayName = newName)
                )
                multiplayerManager.updateLocalDisplayName(newName, _savedFriends.value)
            }
            onProfileChanged()
        }
    }

    fun addFriendByCode(rawCode: String) {
        val code = FriendsRepository.normalizeFriendCode(rawCode)
        if (code.length < 4 || code.equals(multiplayerManager.localFriendCode.value, ignoreCase = true)) return
        scope.launch {
            val existing = _savedFriends.value.firstOrNull {
                it.friendCode.equals(code, ignoreCase = true)
            }
            val discoveredName = multiplayerManager.onlineFriends.value[code]?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            if (existing?.status == FriendRelationStatus.INCOMING_REQUEST) {
                // If they already sent us a request, adding their code confirms the friendship!
                _savedFriends.value = friendsRepository.confirmFriend(
                    friendCode = code,
                    displayName = discoveredName ?: existing.displayName
                )
                multiplayerManager.sendFriendAccept(code)
            } else {
                val targetStatus = if (existing?.status == FriendRelationStatus.CONFIRMED) {
                    FriendRelationStatus.CONFIRMED
                } else {
                    FriendRelationStatus.SENT
                }
                val updated = friendsRepository.addOrUpdateFriend(
                    friendCode = code,
                    displayName = discoveredName ?: existing?.displayName ?: "Player ($code)",
                    status = targetStatus
                )
                _savedFriends.value = updated
                multiplayerManager.sendFriendRequestAndPing(code)
            }
        }
    }

    fun confirmFriendRequest(friendCode: String) {
        val code = FriendsRepository.normalizeFriendCode(friendCode)
        if (code.length < 4) return
        scope.launch {
            val discoveredName = multiplayerManager.onlineFriends.value[code]?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            _savedFriends.value = friendsRepository.confirmFriend(
                friendCode = code,
                displayName = discoveredName
            )
            multiplayerManager.sendFriendAccept(code)
        }
    }

    fun denyOrCancelFriendRequest(friendCode: String) {
        val code = FriendsRepository.normalizeFriendCode(friendCode)
        if (code.length < 4) return
        scope.launch {
            _savedFriends.value = friendsRepository.removeFriend(code)
            multiplayerManager.sendFriendDeny(code)
        }
    }

    fun removeSavedFriend(friendCode: String) {
        val code = FriendsRepository.normalizeFriendCode(friendCode)
        scope.launch {
            _savedFriends.value = friendsRepository.removeFriend(code)
            multiplayerManager.sendFriendDeny(code)
        }
    }

    fun refreshFriendsOnlineStatus() {
        multiplayerManager.pingSavedFriends(_savedFriends.value)
    }

    fun onFriendDiscoveredOrUpdated(friendCode: String, displayName: String, lanIp: String?) {
        scope.launch {
            _savedFriends.value = friendsRepository.updateExistingFriendProfile(
                friendCode = friendCode,
                displayName = displayName,
                lastKnownLanIp = lanIp
            )
        }
    }

    fun onFriendRequestReceived(friendCode: String, displayName: String, lanIp: String?) {
        scope.launch {
            val (updated, autoAccepted) = friendsRepository.receiveIncomingFriendRequest(
                friendCode = friendCode,
                displayName = displayName,
                lastKnownLanIp = lanIp
            )
            _savedFriends.value = updated
            if (autoAccepted) {
                multiplayerManager.sendFriendAccept(friendCode)
            }
        }
    }

    fun onFriendRequestAccepted(friendCode: String, displayName: String, lanIp: String?) {
        scope.launch {
            _savedFriends.value = friendsRepository.confirmFriend(
                friendCode = friendCode,
                displayName = displayName,
                lastKnownLanIp = lanIp
            )
        }
    }

    fun onFriendRequestDenied(friendCode: String) {
        scope.launch {
            _savedFriends.value = friendsRepository.removeFriend(friendCode)
        }
    }
}
