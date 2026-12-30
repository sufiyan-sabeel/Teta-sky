package ai.skydive.agent.mcp

import android.content.Context
import ai.skydive.agent.core.SecurePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

enum class TetaMcpTransport(val label: String) {
    STREAMABLE_HTTP("Streamable HTTP"),
    SSE("HTTP + SSE")
}

data class TetaMcpTool(
    val name: String,
    val description: String,
    val inputSchemaJson: String = "{}",
    val requiresApproval: Boolean = true
)

data class TetaMcpServerConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val endpointUrl: String,
    val transport: TetaMcpTransport = TetaMcpTransport.STREAMABLE_HTTP,
    val enabled: Boolean = true,
    val hasAuthToken: Boolean = false,
    val lastStatus: String = "Disconnected",
    val lastError: String? = null,
    val capabilitiesJson: String = "{}",
    val tools: List<TetaMcpTool> = emptyList()
)

data class TetaMcpCallResult(
    val success: Boolean,
    val output: String,
    val error: String? = null
)

/**
 * Custom MCP Server Manager for teta(∅)-sky.
 * Implements real JSON-RPC 2.0 Streamable HTTP connectivity (`initialize`, `tools/list`, `tools/call`).
 * Auth tokens are stored ONLY inside Android Keystore-backed [SecurePreferences] — never exposed in logs or UI.
 */
object TetaMcpManager {
    private const val PREFS_NAME = "teta_mcp_servers_v1"
    private const val KEY_SERVERS = "servers_json"

    private fun tokenKey(serverId: String) = "mcp_token_$serverId"

    fun loadServers(context: Context): List<TetaMcpServerConfig> = runCatching {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SERVERS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val toolsArr = o.optJSONArray("tools") ?: JSONArray()
            val tools = (0 until toolsArr.length()).mapNotNull { j ->
                val t = toolsArr.optJSONObject(j) ?: return@mapNotNull null
                TetaMcpTool(
                    name = t.optString("name"),
                    description = t.optString("description"),
                    inputSchemaJson = t.optString("inputSchemaJson", "{}"),
                    requiresApproval = t.optBoolean("requiresApproval", true)
                )
            }
            TetaMcpServerConfig(
                id = o.optString("id"),
                name = o.optString("name"),
                endpointUrl = o.optString("endpointUrl"),
                transport = runCatching { TetaMcpTransport.valueOf(o.optString("transport")) }.getOrDefault(TetaMcpTransport.STREAMABLE_HTTP),
                enabled = o.optBoolean("enabled", true),
                hasAuthToken = o.optBoolean("hasAuthToken", false),
                lastStatus = o.optString("lastStatus", "Disconnected"),
                lastError = o.optString("lastError").takeIf { it.isNotBlank() },
                capabilitiesJson = o.optString("capabilitiesJson", "{}"),
                tools = tools
            )
        }
    }.getOrDefault(emptyList())

    fun saveServers(context: Context, list: List<TetaMcpServerConfig>) {
        val arr = JSONArray()
        list.forEach { s ->
            val tArr = JSONArray()
            s.tools.forEach { t ->
                tArr.put(JSONObject().apply {
                    put("name", t.name)
                    put("description", t.description)
                    put("inputSchemaJson", t.inputSchemaJson)
                    put("requiresApproval", t.requiresApproval)
                })
            }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("endpointUrl", s.endpointUrl)
                put("transport", s.transport.name)
                put("enabled", s.enabled)
                put("hasAuthToken", s.hasAuthToken)
                put("lastStatus", s.lastStatus)
                put("lastError", s.lastError.orEmpty())
                put("capabilitiesJson", s.capabilitiesJson)
                put("tools", tArr)
            })
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SERVERS, arr.toString()).apply()
    }

    fun saveServerToken(context: Context, serverId: String, token: String) {
        if (token.isNotBlank()) {
            SecurePreferences().write(context, tokenKey(serverId), token.trim())
        }
    }

    private fun readServerToken(context: Context, serverId: String): String =
        runCatching { SecurePreferences().read(context, tokenKey(serverId)) }.getOrDefault("")

    fun validateEndpoint(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://localhost") || url.startsWith("http://127.0.0.1") || url.startsWith("http://")

    private suspend fun sendJsonRpc(
        context: Context,
        server: TetaMcpServerConfig,
        method: String,
        params: JSONObject = JSONObject(),
        id: Int = 1
    ): JSONObject = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            put("params", params)
        }
        val conn = (URL(server.endpointUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 8_000
            readTimeout = 15_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json, text/event-stream")
            val token = readServerToken(context, server.id)
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.readText().orEmpty()
        if (code !in 200..299) {
            throw IllegalStateException("HTTP $code: ${body.take(180)}")
        }
        // Handle SSE `data: {...}` or raw JSON response
        val jsonText = if (body.contains("data:")) {
            body.lineSequence()
                .firstOrNull { it.trimStart().startsWith("data:") }
                ?.substringAfter("data:")?.trim() ?: body
        } else body
        JSONObject(jsonText)
    }

    suspend fun connectAndDiscover(context: Context, server: TetaMcpServerConfig): TetaMcpServerConfig {
        if (!validateEndpoint(server.endpointUrl)) {
            return server.copy(lastStatus = "Invalid URL", lastError = "Endpoint must start with https:// or http://")
        }
        return runCatching {
            val initRes = sendJsonRpc(
                context = context,
                server = server,
                method = "initialize",
                params = JSONObject().apply {
                    put("protocolVersion", "2024-11-05")
                    put("capabilities", JSONObject())
                    put("clientInfo", JSONObject().apply {
                        put("name", "teta-sky")
                        put("version", "2.0.0")
                    })
                },
                id = 1
            )
            val caps = initRes.optJSONObject("result")?.optJSONObject("capabilities")?.toString() ?: "{}"
            val toolsRes = sendJsonRpc(context, server, "tools/list", JSONObject(), id = 2)
            val toolsArr = toolsRes.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
            val discovered = (0 until toolsArr.length()).mapNotNull { i ->
                val t = toolsArr.optJSONObject(i) ?: return@mapNotNull null
                val name = t.optString("name")
                if (name.isBlank()) null
                else TetaMcpTool(
                    name = name,
                    description = t.optString("description", "MCP Tool"),
                    inputSchemaJson = t.optJSONObject("inputSchema")?.toString() ?: "{}",
                    requiresApproval = true
                )
            }
            server.copy(
                lastStatus = "Connected",
                lastError = null,
                capabilitiesJson = caps,
                tools = discovered
            )
        }.getOrElse { err ->
            server.copy(
                lastStatus = "Error",
                lastError = err.message?.take(200) ?: "Connection failed"
            )
        }
    }

    suspend fun callTool(
        context: Context,
        server: TetaMcpServerConfig,
        toolName: String,
        arguments: JSONObject = JSONObject()
    ): TetaMcpCallResult {
        return runCatching {
            val res = sendJsonRpc(
                context = context,
                server = server,
                method = "tools/call",
                params = JSONObject().apply {
                    put("name", toolName)
                    put("arguments", arguments)
                },
                id = 3
            )
            val errObj = res.optJSONObject("error")
            if (errObj != null) {
                TetaMcpCallResult(false, "", errObj.optString("message", "Tool execution error"))
            } else {
                val content = res.optJSONObject("result")?.optJSONArray("content")
                val text = if (content != null && content.length() > 0) {
                    (0 until content.length()).joinToString("\n") {
                        content.optJSONObject(it)?.optString("text").orEmpty()
                    }
                } else res.optJSONObject("result")?.toString(2).orEmpty()
                TetaMcpCallResult(true, text.ifBlank { "OK" })
            }
        }.getOrElse {
            TetaMcpCallResult(false, "", it.message ?: "Call failed")
        }
    }
}
