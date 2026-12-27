package io.droidnux.app.ui

import org.json.JSONArray
import org.json.JSONObject

/**
 * E27: multi-chat session persistence. The whole session map is stored as one JSON
 * document in DataStore (single preference), capped at the newest [MAX_SESSIONS]
 * sessions and the last [MAX_MESSAGES_PER_SESSION] messages of each, so the payload
 * stays far below DataStore's value-size ceiling. Decoding is forgiving: a corrupt
 * session or message is skipped, never fatal to startup.
 */
object ChatSessionStore {

    private const val MAX_SESSIONS = 20
    private const val MAX_MESSAGES_PER_SESSION = 300

    data class Loaded(
        val sessions: Map<String, List<ChatMessage>>,
        val created: Map<String, Long>,
        val activeId: String,
        /** E28: user-chosen titles (rename), keyed by session id; empty for older documents. */
        val titles: Map<String, String> = emptyMap(),
    )

    fun encode(
        sessions: Map<String, List<ChatMessage>>,
        created: Map<String, Long>,
        activeId: String,
        titles: Map<String, String> = emptyMap(),
    ): String {
        val root = JSONObject()
        root.put("v", 1)
        root.put("active", activeId)
        val arr = JSONArray()
        val orderedIds = sessions.keys
            .sortedByDescending { created[it] ?: 0L }
            .take(MAX_SESSIONS)
        for (id in orderedIds) {
            val session = JSONObject()
            session.put("id", id)
            session.put("created", created[id] ?: 0L)
            titles[id]?.takeIf { it.isNotBlank() }?.let { session.put("title", it) }
            val messages = JSONArray()
            for (message in sessions[id].orEmpty().takeLast(MAX_MESSAGES_PER_SESSION)) {
                val entry = JSONObject()
                entry.put("i", message.id)
                entry.put("u", message.isUser)
                entry.put("t", message.text)
                message.stats?.let { entry.put("s", it) }
                if (message.cancelled) entry.put("c", true)
                message.backend?.let { entry.put("b", it) }
                if (!message.qualityOk) {
                    entry.put("q", false)
                    message.qualityIssues?.let { entry.put("qi", it) }
                }
                messages.put(entry)
            }
            session.put("msgs", messages)
            arr.put(session)
        }
        root.put("sessions", arr)
        return root.toString()
    }

    fun decode(json: String): Loaded? = runCatching {
        val root = JSONObject(json)
        val arr = root.optJSONArray("sessions") ?: return@runCatching null
        val sessions = LinkedHashMap<String, List<ChatMessage>>()
        val created = HashMap<String, Long>()
        val titles = HashMap<String, String>()
        for (index in 0 until arr.length()) {
            val session = arr.optJSONObject(index) ?: continue
            val id = session.optString("id")
            if (id.isBlank()) continue
            created[id] = session.optLong("created", 0L)
            session.optString("title").trim().takeIf { it.isNotBlank() }?.let { titles[id] = it }
            val messagesArray = session.optJSONArray("msgs") ?: JSONArray()
            val messages = ArrayList<ChatMessage>(messagesArray.length())
            for (j in 0 until messagesArray.length()) {
                val entry = messagesArray.optJSONObject(j) ?: continue
                messages += ChatMessage(
                    id = entry.optString("i", "restored-$j"),
                    isUser = entry.optBoolean("u", false),
                    text = entry.optString("t", ""),
                    stats = entry.optString("s").ifBlank { null },
                    cancelled = entry.optBoolean("c", false),
                    backend = entry.optString("b").ifBlank { null },
                    qualityOk = entry.optBoolean("q", true),
                    qualityIssues = entry.optString("qi").ifBlank { null },
                )
            }
            sessions[id] = messages
        }
        if (sessions.isEmpty()) {
            null
        } else {
            Loaded(
                sessions = sessions,
                created = created,
                activeId = root.optString("active", ""),
                titles = titles,
            )
        }
    }.getOrNull()
}
