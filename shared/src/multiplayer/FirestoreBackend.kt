package com.example.davidsmonopoly.multiplayer

import com.example.davidsmonopoly.multiplayer.SimpleJson.asArr
import com.example.davidsmonopoly.multiplayer.SimpleJson.asLong
import com.example.davidsmonopoly.multiplayer.SimpleJson.asObj
import com.example.davidsmonopoly.multiplayer.SimpleJson.asStr
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

data class FirebaseAuthSession(
    val uid: String,
    val idToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
)

data class FirestoreRoomDoc(
    val code: String,
    val hostUid: String,
    val status: String,
    val syncSeq: Long,
    val lobbyPayload: String,
    val gameSyncPayload: String,
    val memberUids: List<String>,
    val updatedAt: Long,
)

data class FirestoreActionDoc(
    val actionId: String,
    val senderUid: String,
    val payload: String,
    val createdAt: Long,
)

data class FirestoreNoticeDoc(
    val targetUid: String,
    val seq: Long,
    val sessionPayload: String,
    val errorPayload: String,
    val errorSeq: Long,
)

interface FirestoreBackend {
    suspend fun ensureSignedIn(): FirebaseAuthSession
    suspend fun getRoom(roomCode: String): FirestoreRoomDoc?
    suspend fun createRoom(doc: FirestoreRoomDoc)
    suspend fun updateRoom(doc: FirestoreRoomDoc)
    suspend fun deleteRoom(roomCode: String)
    suspend fun createAction(roomCode: String, senderUid: String, payload: String, createdAt: Long): String
    suspend fun listActions(roomCode: String): List<FirestoreActionDoc>
    suspend fun deleteAction(roomCode: String, actionId: String)
    suspend fun upsertNotice(roomCode: String, doc: FirestoreNoticeDoc)
    suspend fun getNotice(roomCode: String, targetUid: String): FirestoreNoticeDoc?
    suspend fun close()
}

class KtorFirestoreBackend(
    private val config: FirebaseConfig = FirebaseConfig.Default,
    private val clientFactory: () -> HttpClient = ::createPlatformHttpClient,
) : FirestoreBackend {

    private val authMutex = Mutex()
    private var httpClient: HttpClient? = null
    private var authSession: FirebaseAuthSession? = null

    private fun client(): HttpClient = httpClient ?: clientFactory().also { httpClient = it }

    override suspend fun ensureSignedIn(): FirebaseAuthSession = authMutex.withLock {
        val now = Clock.System.now().toEpochMilliseconds()
        val existing = authSession
        if (existing != null && now < existing.expiresAtMs - 60_000L) {
            return@withLock existing
        }
        if (existing != null && existing.refreshToken.isNotEmpty()) {
            val refreshed = runCatching { refreshIdToken(existing) }.getOrNull()
            if (refreshed != null) {
                authSession = refreshed
                return@withLock refreshed
            }
        }
        val created = signInAnonymously()
        authSession = created
        created
    }

    private suspend fun signInAnonymously(): FirebaseAuthSession {
        val response = client().post(config.anonymousSignUpUrl) {
            contentType(ContentType.Application.Json)
            setBody("""{"returnSecureToken":true}""")
        }
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            error("Firebase sign-in failed (${response.status.value}): ${extractErrorMessage(text)}")
        }
        val root = SimpleJson.parse(text).asObj() ?: error("Invalid Firebase auth response")
        val uid = root["localId"].asStr() ?: error("Missing localId in Firebase auth response")
        val idToken = root["idToken"].asStr() ?: error("Missing idToken in Firebase auth response")
        val refreshToken = root["refreshToken"].asStr().orEmpty()
        val expiresInSec = root["expiresIn"].asLong() ?: 3600L
        return FirebaseAuthSession(
            uid = uid,
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtMs = Clock.System.now().toEpochMilliseconds() + expiresInSec * 1000L,
        )
    }

    private suspend fun refreshIdToken(current: FirebaseAuthSession): FirebaseAuthSession {
        val response = client().post(config.tokenRefreshUrl) {
            contentType(ContentType.Application.Json)
            setBody(
                """{"grant_type":"refresh_token","refresh_token":${SimpleJson.quote(current.refreshToken)}}""",
            )
        }
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            error("Firebase token refresh failed (${response.status.value})")
        }
        val root = SimpleJson.parse(text).asObj() ?: error("Invalid refresh response")
        val idToken = root["id_token"].asStr() ?: error("Missing id_token")
        val refreshToken = root["refresh_token"].asStr() ?: current.refreshToken
        val uid = root["user_id"].asStr() ?: current.uid
        val expiresInSec = root["expires_in"].asLong() ?: 3600L
        return FirebaseAuthSession(
            uid = uid,
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtMs = Clock.System.now().toEpochMilliseconds() + expiresInSec * 1000L,
        )
    }

    override suspend fun getRoom(roomCode: String): FirestoreRoomDoc? {
        val token = ensureSignedIn().idToken
        val response = client().get("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (response.status == HttpStatusCode.NotFound) return null
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            error("Failed to read lobby (${response.status.value}): ${extractErrorMessage(text)}")
        }
        val root = SimpleJson.parse(text).asObj() ?: return null
        return parseRoomDoc(root)
    }

    override suspend fun createRoom(doc: FirestoreRoomDoc) {
        val token = ensureSignedIn().idToken
        val response = client().post("${config.firestoreDocumentsBaseUrl}/rooms?documentId=${doc.code}") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(encodeRoomFields(doc))
        }
        if (response.status != HttpStatusCode.OK) {
            val text = response.bodyAsText()
            error("Failed to create lobby (${response.status.value}): ${extractErrorMessage(text)}")
        }
    }

    override suspend fun updateRoom(doc: FirestoreRoomDoc) {
        val token = ensureSignedIn().idToken
        val response = client().patch("${config.firestoreDocumentsBaseUrl}/rooms/${doc.code}?currentDocument.exists=true") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(encodeRoomFields(doc))
        }
        if (response.status != HttpStatusCode.OK) {
            val text = response.bodyAsText()
            error("Failed to sync lobby (${response.status.value}): ${extractErrorMessage(text)}")
        }
    }

    override suspend fun deleteRoom(roomCode: String) {
        val token = ensureSignedIn().idToken
        client().delete("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
    }

    override suspend fun createAction(
        roomCode: String,
        senderUid: String,
        payload: String,
        createdAt: Long,
    ): String {
        val token = ensureSignedIn().idToken
        val body = buildString {
            append("""{"fields":{""")
            append(""""senderUid":{"stringValue":${SimpleJson.quote(senderUid)}},""")
            append(""""payload":{"stringValue":${SimpleJson.quote(payload)}},""")
            append(""""createdAt":{"integerValue":${SimpleJson.quote(createdAt.toString())}}""")
            append("""}}""")
        }
        val response = client().post("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode/actions") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            error("Failed to send action (${response.status.value}): ${extractErrorMessage(text)}")
        }
        val root = SimpleJson.parse(text).asObj()
        val fullName = root?.get("name").asStr().orEmpty()
        return fullName.substringAfterLast('/')
    }

    override suspend fun listActions(roomCode: String): List<FirestoreActionDoc> {
        val token = ensureSignedIn().idToken
        val response = client().get("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode/actions?pageSize=50") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (response.status == HttpStatusCode.NotFound) return emptyList()
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            error("Failed to poll actions (${response.status.value}): ${extractErrorMessage(text)}")
        }
        val root = SimpleJson.parse(text).asObj() ?: return emptyList()
        val docs = root["documents"].asArr() ?: return emptyList()
        return docs.mapNotNull { item ->
            val obj = item.asObj() ?: return@mapNotNull null
            parseActionDoc(obj)
        }.sortedWith(compareBy<FirestoreActionDoc> { it.createdAt }.thenBy { it.actionId })
    }

    override suspend fun deleteAction(roomCode: String, actionId: String) {
        val token = ensureSignedIn().idToken
        client().delete("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode/actions/$actionId") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
    }

    override suspend fun upsertNotice(roomCode: String, doc: FirestoreNoticeDoc) {
        val token = ensureSignedIn().idToken
        val body = buildString {
            append("""{"fields":{""")
            append(""""targetUid":{"stringValue":${SimpleJson.quote(doc.targetUid)}},""")
            append(""""seq":{"integerValue":${SimpleJson.quote(doc.seq.toString())}},""")
            append(""""sessionPayload":{"stringValue":${SimpleJson.quote(doc.sessionPayload)}},""")
            append(""""errorPayload":{"stringValue":${SimpleJson.quote(doc.errorPayload)}},""")
            append(""""errorSeq":{"integerValue":${SimpleJson.quote(doc.errorSeq.toString())}}""")
            append("""}}""")
        }
        val response = client().patch("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode/notices/${doc.targetUid}") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        if (response.status != HttpStatusCode.OK) {
            val text = response.bodyAsText()
            error("Failed to write player notice (${response.status.value}): ${extractErrorMessage(text)}")
        }
    }

    override suspend fun getNotice(roomCode: String, targetUid: String): FirestoreNoticeDoc? {
        val token = ensureSignedIn().idToken
        val response = client().get("${config.firestoreDocumentsBaseUrl}/rooms/$roomCode/notices/$targetUid") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        if (response.status == HttpStatusCode.NotFound) return null
        val text = response.bodyAsText()
        if (response.status != HttpStatusCode.OK) {
            error("Failed to read player notice (${response.status.value}): ${extractErrorMessage(text)}")
        }
        val root = SimpleJson.parse(text).asObj() ?: return null
        return parseNoticeDoc(root)
    }

    override suspend fun close() {
        runCatching { httpClient?.close() }
        httpClient = null
    }

    private fun encodeRoomFields(doc: FirestoreRoomDoc): String = buildString {
        append("""{"fields":{""")
        append(""""code":{"stringValue":${SimpleJson.quote(doc.code)}},""")
        append(""""hostUid":{"stringValue":${SimpleJson.quote(doc.hostUid)}},""")
        append(""""status":{"stringValue":${SimpleJson.quote(doc.status)}},""")
        append(""""syncSeq":{"integerValue":${SimpleJson.quote(doc.syncSeq.toString())}},""")
        append(""""lobbyPayload":{"stringValue":${SimpleJson.quote(doc.lobbyPayload)}},""")
        append(""""gameSyncPayload":{"stringValue":${SimpleJson.quote(doc.gameSyncPayload)}},""")
        append(""""memberUids":{"arrayValue":{"values":[""")
        doc.memberUids.forEachIndexed { idx, uid ->
            if (idx > 0) append(',')
            append("""{"stringValue":${SimpleJson.quote(uid)}}""")
        }
        append("""]}},""")
        append(""""updatedAt":{"integerValue":${SimpleJson.quote(doc.updatedAt.toString())}}""")
        append("""}}""")
    }

    private fun parseRoomDoc(root: Map<String, JsonValue>): FirestoreRoomDoc? {
        val fields = root["fields"].asObj() ?: return null
        val memberValues = fields["memberUids"].asObj()
            ?.get("arrayValue").asObj()
            ?.get("values").asArr()
            ?.mapNotNull { it.asObj()?.get("stringValue").asStr() }
            ?: emptyList()
        return FirestoreRoomDoc(
            code = fields.strField("code") ?: return null,
            hostUid = fields.strField("hostUid") ?: return null,
            status = fields.strField("status") ?: return null,
            syncSeq = fields.intField("syncSeq") ?: 0L,
            lobbyPayload = fields.strField("lobbyPayload").orEmpty(),
            gameSyncPayload = fields.strField("gameSyncPayload").orEmpty(),
            memberUids = memberValues,
            updatedAt = fields.intField("updatedAt") ?: 0L,
        )
    }

    private fun parseActionDoc(root: Map<String, JsonValue>): FirestoreActionDoc? {
        val actionId = root["name"].asStr()?.substringAfterLast('/') ?: return null
        val fields = root["fields"].asObj() ?: return null
        return FirestoreActionDoc(
            actionId = actionId,
            senderUid = fields.strField("senderUid") ?: return null,
            payload = fields.strField("payload") ?: return null,
            createdAt = fields.intField("createdAt") ?: 0L,
        )
    }

    private fun parseNoticeDoc(root: Map<String, JsonValue>): FirestoreNoticeDoc? {
        val fields = root["fields"].asObj() ?: return null
        return FirestoreNoticeDoc(
            targetUid = fields.strField("targetUid") ?: return null,
            seq = fields.intField("seq") ?: 0L,
            sessionPayload = fields.strField("sessionPayload").orEmpty(),
            errorPayload = fields.strField("errorPayload").orEmpty(),
            errorSeq = fields.intField("errorSeq") ?: 0L,
        )
    }

    private fun Map<String, JsonValue>.strField(name: String): String? =
        this[name].asObj()?.get("stringValue").asStr()

    private fun Map<String, JsonValue>.intField(name: String): Long? =
        this[name].asObj()?.get("integerValue").asLong()

    private fun extractErrorMessage(body: String): String {
        val root = SimpleJson.parse(body).asObj() ?: return body.take(160)
        return root["error"].asObj()?.get("message").asStr() ?: body.take(160)
    }
}
