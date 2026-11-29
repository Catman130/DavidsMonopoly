package com.example.davidsmonopoly.multiplayer

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random
import kotlin.time.Clock

/**
 * Cloud Firestore implementation of [MultiplayerTransport].
 *
 * - The lobby host runs an authoritative [OnlineRoomManager] in-app, publishes lobby & live match
 *   snapshots (including live Orbital Blackjack card flips) to `rooms/{code}`, and polls
 *   `rooms/{code}/actions` for guest intents.
 * - Guests submit signed [ClientMessage] actions to `rooms/{code}/actions` and watch
 *   `rooms/{code}` + `rooms/{code}/notices/{uid}` for real-time updates.
 */
class FirestoreMultiplayerTransport(
    private val backend: FirestoreBackend = KtorFirestoreBackend(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
    private val roomTimings: OnlineRoomTimings = OnlineRoomTimings(),
    private val randomFactory: () -> Random = { Random.Default },
    private val codeRandom: Random = Random.Default,
) : MultiplayerTransport {

    private enum class Role { NONE, HOST, GUEST }

    private val _incoming = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 64)
    override val incoming: SharedFlow<ServerMessage> = _incoming.asSharedFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    override val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val syncMutex = Mutex()

    private var localUid: String? = null
    private var role: Role = Role.NONE
    private var activeRoomCode: String? = null
    private var pollJob: Job? = null

    // Host-mode state
    private var hostRoomManager: OnlineRoomManager? = null
    private var roomCreatedInCloud: Boolean = false
    private var hostSyncSeq: Long = 0L
    private var hostStatus: String = "WAITING"
    private var hostLobbyEncoded: String = ""
    private var hostGameSyncEncoded: String = ""
    private val hostKnownGuestUids = linkedSetOf<String>()
    private val hostProcessedActionIds = mutableSetOf<String>()
    private val hostGuestNotices = mutableMapOf<String, FirestoreNoticeDoc>()

    // Guest-mode state
    private var guestLastSyncSeq: Long = -1L
    private var guestLastLobbyEncoded: String = ""
    private var guestLastGameSyncEncoded: String = ""
    private var guestLastSessionPayload: String = ""
    private var guestLastErrorSeq: Long = 0L

    override suspend fun connect(serverUrl: String): Boolean {
        stopActiveSession(notifyCloud = false)
        _lastError.value = null
        _connectionStatus.value = ConnectionStatus.CONNECTING

        return try {
            val auth = backend.ensureSignedIn()
            localUid = auth.uid
            _connectionStatus.value = ConnectionStatus.CONNECTED
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _lastError.value = e.message ?: "Could not connect to Firebase Cloud Firestore."
            _connectionStatus.value = ConnectionStatus.ERROR
            false
        }
    }

    override suspend fun send(message: ClientMessage): Boolean {
        val uid = localUid ?: return false
        return try {
            when (message) {
                is ClientMessage.CreateLobby -> handleCreateAsHost(uid, message)
                is ClientMessage.JoinLobby -> handleJoinAsGuest(uid, message.roomCode, message)
                is ClientMessage.Reconnect -> handleJoinAsGuest(uid, message.roomCode, message)
                else -> handleActiveMessage(uid, message)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: "Cloud sync error"
            _lastError.value = msg
            _incoming.emit(ServerMessage.ErrorNotice(msg))
            false
        }
    }

    override suspend fun disconnect() {
        stopActiveSession(notifyCloud = true)
        _connectionStatus.value = ConnectionStatus.DISCONNECTED
    }

    private suspend fun handleCreateAsHost(hostUid: String, msg: ClientMessage.CreateLobby) {
        stopActiveSession(notifyCloud = false)
        role = Role.HOST
        roomCreatedInCloud = false
        hostSyncSeq = 0L
        hostStatus = "WAITING"
        hostLobbyEncoded = ""
        hostGameSyncEncoded = ""
        hostKnownGuestUids.clear()
        hostProcessedActionIds.clear()
        hostGuestNotices.clear()

        val manager = OnlineRoomManager(
            scope = scope,
            sendToConnection = { targetUid, serverMsg ->
                handleHostOutboundMessage(hostUid, targetUid, serverMsg)
            },
            randomFactory = randomFactory,
            codeRandom = codeRandom,
            timings = roomTimings,
        )
        hostRoomManager = manager
        manager.handleMessage(hostUid, msg)

        val roomCode = activeRoomCode ?: error("Lobby room code was not assigned")
        pollJob = scope.launch {
            runHostActionPoller(roomCode)
        }
    }

    private suspend fun handleHostOutboundMessage(
        hostUid: String,
        targetUid: String,
        serverMsg: ServerMessage,
    ) {
        if (targetUid == hostUid) {
            if (serverMsg is ServerMessage.SessionAssigned) {
                activeRoomCode = serverMsg.roomCode
            }
            _incoming.emit(serverMsg)
        }

        // Write authoritative room/notice state to Firestore under lock so syncSeq stays monotonic
        syncMutex.withLock {
            if (role != Role.HOST) return
            when (serverMsg) {
                is ServerMessage.SessionAssigned -> {
                    activeRoomCode = serverMsg.roomCode
                    if (targetUid != hostUid) {
                        hostKnownGuestUids.add(targetUid)
                        val prev = hostGuestNotices[targetUid]
                        val next = FirestoreNoticeDoc(
                            targetUid = targetUid,
                            seq = (prev?.seq ?: 0L) + 1L,
                            sessionPayload = MultiplayerCodec.encodeServerMessage(serverMsg),
                            errorPayload = prev?.errorPayload.orEmpty(),
                            errorSeq = prev?.errorSeq ?: 0L,
                        )
                        hostGuestNotices[targetUid] = next
                        runCatching { backend.upsertNotice(serverMsg.roomCode, next) }
                    }
                }

                is ServerMessage.ErrorNotice -> {
                    val code = activeRoomCode ?: return
                    if (targetUid != hostUid) {
                        val prev = hostGuestNotices[targetUid]
                        val next = FirestoreNoticeDoc(
                            targetUid = targetUid,
                            seq = (prev?.seq ?: 0L) + 1L,
                            sessionPayload = prev?.sessionPayload.orEmpty(),
                            errorPayload = MultiplayerCodec.encodeServerMessage(serverMsg),
                            errorSeq = (prev?.errorSeq ?: 0L) + 1L,
                        )
                        hostGuestNotices[targetUid] = next
                        runCatching { backend.upsertNotice(code, next) }
                    }
                }

                is ServerMessage.LobbyUpdated -> {
                    // OnlineRoomManager fans out the same LobbyUpdated to every connected member;
                    // write to Firestore only once per distinct update (when delivering to hostUid).
                    if (targetUid != hostUid) return
                    val code = serverMsg.lobby.code
                    activeRoomCode = code
                    hostStatus = serverMsg.lobby.status.name
                    val encoded = MultiplayerCodec.encodeServerMessage(serverMsg)
                    if (encoded == hostLobbyEncoded && roomCreatedInCloud) return
                    hostLobbyEncoded = encoded
                    publishHostRoomDocLocked(hostUid, code)
                }

                is ServerMessage.GameSync -> {
                    if (targetUid != hostUid) return
                    val code = activeRoomCode ?: return
                    val encoded = MultiplayerCodec.encodeServerMessage(serverMsg)
                    if (encoded == hostGameSyncEncoded) return
                    hostGameSyncEncoded = encoded
                    publishHostRoomDocLocked(hostUid, code)
                }

                is ServerMessage.LobbyClosed -> {
                    if (targetUid != hostUid) return
                    val code = activeRoomCode ?: return
                    hostStatus = "CLOSED"
                    publishHostRoomDocLocked(hostUid, code)
                }
            }
        }
    }

    private suspend fun publishHostRoomDocLocked(hostUid: String, roomCode: String) {
        hostSyncSeq += 1L
        val members = buildList {
            add(hostUid)
            for (g in hostKnownGuestUids) {
                if (size < 4 && g != hostUid) add(g)
            }
        }
        val doc = FirestoreRoomDoc(
            code = roomCode,
            hostUid = hostUid,
            status = hostStatus,
            syncSeq = hostSyncSeq,
            lobbyPayload = hostLobbyEncoded,
            gameSyncPayload = hostGameSyncEncoded,
            memberUids = members,
            updatedAt = nowEpochMs(),
        )
        if (!roomCreatedInCloud) {
            backend.createRoom(doc)
            roomCreatedInCloud = true
        } else {
            backend.updateRoom(doc)
        }
    }

    private suspend fun runHostActionPoller(roomCode: String) {
        while (scope.isActive && role == Role.HOST && activeRoomCode == roomCode) {
            try {
                val actions = backend.listActions(roomCode)
                for (action in actions) {
                    if (!hostProcessedActionIds.add(action.actionId)) continue
                    runCatching { backend.deleteAction(roomCode, action.actionId) }
                    val decoded = MultiplayerCodec.decodeClientMessage(action.payload)
                    if (decoded != null) {
                        hostRoomManager?.handleMessage(action.senderUid, decoded)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Transient poll glitch; retry on next tick
            }
            if (pollIntervalMs > 0L) delay(pollIntervalMs) else break
        }
    }

    private suspend fun handleJoinAsGuest(
        guestUid: String,
        rawRoomCode: String,
        msg: ClientMessage,
    ) {
        stopActiveSession(notifyCloud = false)
        val normalizedCode = LobbyCodeGenerator.normalize(rawRoomCode)
        val existing = backend.getRoom(normalizedCode)
        if (existing == null || existing.status == "CLOSED") {
            _incoming.emit(ServerMessage.ErrorNotice("Lobby code not found."))
            return
        }

        role = Role.GUEST
        activeRoomCode = normalizedCode
        guestLastSyncSeq = -1L
        guestLastLobbyEncoded = ""
        guestLastGameSyncEncoded = ""
        guestLastSessionPayload = ""
        guestLastErrorSeq = 0L

        backend.createAction(
            roomCode = normalizedCode,
            senderUid = guestUid,
            payload = MultiplayerCodec.encodeClientMessage(msg),
            createdAt = nowEpochMs(),
        )

        pollJob = scope.launch {
            runGuestRoomPoller(normalizedCode, guestUid)
        }
    }

    private suspend fun runGuestRoomPoller(roomCode: String, guestUid: String) {
        while (scope.isActive && role == Role.GUEST && activeRoomCode == roomCode) {
            try {
                pollGuestOnce(roomCode, guestUid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Transient poll error; retry on next tick
            }
            if (pollIntervalMs > 0L) delay(pollIntervalMs) else break
        }
    }

    /** Exposed internally so tests with [pollIntervalMs] = 0 can drive single poll ticks deterministically. */
    internal suspend fun pollOnceForTesting() {
        val code = activeRoomCode ?: return
        val uid = localUid ?: return
        when (role) {
            Role.HOST -> {
                val actions = backend.listActions(code)
                for (action in actions) {
                    if (!hostProcessedActionIds.add(action.actionId)) continue
                    runCatching { backend.deleteAction(code, action.actionId) }
                    val decoded = MultiplayerCodec.decodeClientMessage(action.payload)
                    if (decoded != null) {
                        hostRoomManager?.handleMessage(action.senderUid, decoded)
                    }
                }
            }
            Role.GUEST -> pollGuestOnce(code, uid)
            Role.NONE -> Unit
        }
    }

    private suspend fun pollGuestOnce(roomCode: String, guestUid: String) {
        val notice = backend.getNotice(roomCode, guestUid)
        if (notice != null) {
            if (notice.sessionPayload.isNotEmpty() && notice.sessionPayload != guestLastSessionPayload) {
                guestLastSessionPayload = notice.sessionPayload
                MultiplayerCodec.decodeServerMessage(notice.sessionPayload)?.let { _incoming.emit(it) }
            }
            if (notice.errorSeq > guestLastErrorSeq && notice.errorPayload.isNotEmpty()) {
                guestLastErrorSeq = notice.errorSeq
                MultiplayerCodec.decodeServerMessage(notice.errorPayload)?.let { _incoming.emit(it) }
            }
        }

        val room = backend.getRoom(roomCode)
        if (room == null || room.status == "CLOSED") {
            _incoming.emit(ServerMessage.LobbyClosed("The lobby host ended the session."))
            role = Role.NONE
            activeRoomCode = null
            return
        }

        if (room.syncSeq > guestLastSyncSeq) {
            guestLastSyncSeq = room.syncSeq
            if (room.lobbyPayload.isNotEmpty() && room.lobbyPayload != guestLastLobbyEncoded) {
                guestLastLobbyEncoded = room.lobbyPayload
                MultiplayerCodec.decodeServerMessage(room.lobbyPayload)?.let { _incoming.emit(it) }
            }
            if (room.gameSyncPayload.isNotEmpty() && room.gameSyncPayload != guestLastGameSyncEncoded) {
                guestLastGameSyncEncoded = room.gameSyncPayload
                MultiplayerCodec.decodeServerMessage(room.gameSyncPayload)?.let { _incoming.emit(it) }
            }
        }
    }

    private suspend fun handleActiveMessage(uid: String, msg: ClientMessage) {
        val code = activeRoomCode ?: return
        when (role) {
            Role.HOST -> {
                if (msg is ClientMessage.LeaveLobby) {
                    stopActiveSession(notifyCloud = true)
                } else {
                    hostRoomManager?.handleMessage(uid, msg)
                }
            }

            Role.GUEST -> {
                backend.createAction(
                    roomCode = code,
                    senderUid = uid,
                    payload = MultiplayerCodec.encodeClientMessage(msg),
                    createdAt = nowEpochMs(),
                )
                if (msg is ClientMessage.LeaveLobby) {
                    stopActiveSession(notifyCloud = false)
                }
            }

            Role.NONE -> Unit
        }
    }

    private suspend fun stopActiveSession(notifyCloud: Boolean) {
        pollJob?.cancel()
        pollJob = null

        val wasRole = role
        val prevCode = activeRoomCode
        val uid = localUid

        if (notifyCloud && wasRole == Role.HOST && prevCode != null && uid != null && roomCreatedInCloud) {
            syncMutex.withLock {
                hostStatus = "CLOSED"
                runCatching { publishHostRoomDocLocked(uid, prevCode) }
            }
        }

        role = Role.NONE
        activeRoomCode = null
        hostRoomManager = null
        roomCreatedInCloud = false
    }

    private fun nowEpochMs(): Long = Clock.System.now().toEpochMilliseconds().coerceAtLeast(1L)

    companion object {
        const val DEFAULT_POLL_INTERVAL_MS = 350L
    }
}
