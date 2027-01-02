package com.fkbuddies.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.Closeable
import java.util.UUID
import java.util.zip.CRC32

private val SERVICE = UUID.fromString("8f1d2c3a-5b7e-4c19-9a42-3d6b1e0f7a55")
private fun checksum(s: String) = CRC32().apply { update(s.toByteArray()) }.value.toString(16)

fun makeDrop(invite: String, name: String, raw: String): String {
    // The random tag lets the same words be sent again, while a pasted-twice code is still refused.
    val text = name.ifBlank { "Buddy" } + "\n" + words(raw).joinToString(" ") + "\n" + UUID.randomUUID().toString().take(8)
    val data = Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
    val body = "FBD|" + invite.substringAfter("|") + "|" + data
    return body + "|" + checksum(body)
}

/** Checks a drop code and adds it to the tube. Throws with the reason when it is refused. */
fun addDrop(state: JSONObject, code: String) {
    val tube = state.getJSONObject("tube")
    val drops = tube.getJSONArray("drops")
    val p = code.split("|")
    require(p.size == 4 && p[0] == "FBD" && checksum(p.take(3).joinToString("|")) == p[3]) { "Code is damaged" }
    require(p[1] == tube.getString("id")) { "That code is for another tube" }
    require(drops.length() < SLOTS) { "Tube is full" }
    val all = List(drops.length()) { drops.getJSONObject(it) }
    require(all.none { it.optString("code") == code }) { "Already added" }
    val parts = String(Base64.decode(p[2], Base64.URL_SAFE)).split("\n")
    require(parts.size >= 2) { "Code is damaged" }
    val by = parts[0].trim().take(20)
    val recipe = words(parts[1]).joinToString(" ")
    require(recipe.isNotEmpty()) { "No words in that drop" }
    require(all.count { it.optString("day") == today() && it.optString("by").equals(by, true) } < 3) { "$by has used 3 drops today" }
    drops.put(JSONObject().put("by", by).put("words", recipe).put("code", code).put("day", today()))
    recordBuddy(state, by)
}

/** Direct drops between two phones already paired in Android's Bluetooth settings. */
@SuppressLint("MissingPermission")
@Composable
fun BluetoothPanel(context: Context, name: String, tubeId: String, receive: (String) -> String) {
    val scope = rememberCoroutineScope()
    val open = remember { mutableListOf<Closeable>() }
    var status by remember { mutableStateOf("") }
    var raw by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var asked by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { open.forEach { runCatching { it.close() } } } }
    val allowed = Build.VERSION.SDK_INT < 31 || context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter

    Text("BLUETOOTH", style = MaterialTheme.typography.titleLarge)
    if (!allowed) {
        Button({ (context as Activity).requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 2); asked++ }) { Text("ALLOW BLUETOOTH") }
        if (asked > 0) TextButton({ asked++ }) { Text("I ALLOWED IT • REFRESH") }
        return
    }
    if (adapter == null || !adapter.isEnabled) {
        Text("Turn Bluetooth on, then reopen this tab.")
        return
    }
    fun run(talk: suspend CoroutineScope.() -> Unit) {
        busy = true
        scope.launch {
            runCatching { talk() }.onFailure { status = "Bluetooth failed. Is your buddy waiting and nearby?" }
            busy = false
        }
    }
    suspend fun CoroutineScope.session(socket: BluetoothSocket, body: suspend () -> Unit) {
        open.add(socket)
        val watchdog = launch { delay(20_000); socket.close() }
        try { body() } finally { watchdog.cancel(); socket.close() }
    }

    Button({
        run {
            val server = adapter.listenUsingRfcommWithServiceRecord("FKBuddies", SERVICE)
            open.add(server)
            status = "Waiting up to 60 seconds..."
            val socket = try { withContext(Dispatchers.IO) { server.accept(60_000) } } finally { server.close() }
            session(socket) {
                val input = socket.inputStream.bufferedReader()
                val code = withContext(Dispatchers.IO) {
                    socket.outputStream.write("FBT|$tubeId\n".toByteArray())
                    input.readLine()
                }
                val reply = receive(code)
                status = reply
                withContext(Dispatchers.IO) {
                    socket.outputStream.write((reply + "\n").toByteArray())
                    runCatching { input.readLine() }
                }
            }
        }
    }, enabled = !busy) { Text("RECEIVE A DROP") }

    OutlinedTextField(raw, { raw = it.take(74) }, label = { Text("Your words for a buddy's tube") }, singleLine = true)
    Row { words(raw).forEach { Sketch(it, Modifier.size(96.dp).padding(2.dp)) } }
    val devices = adapter.bondedDevices.orEmpty()
    if (devices.isEmpty()) Text("Pair your buddy's phone in Android's Bluetooth settings first.")
    devices.forEach { device ->
        OutlinedButton({
            run {
                status = "Connecting..."
                val socket = device.createRfcommSocketToServiceRecord(SERVICE)
                session(socket) {
                    status = withContext(Dispatchers.IO) {
                        socket.connect()
                        val input = socket.inputStream.bufferedReader()
                        val invite = input.readLine()
                        socket.outputStream.write((makeDrop(invite, name, raw) + "\n").toByteArray())
                        input.readLine()
                    }
                }
            }
        }, enabled = !busy && words(raw).isNotEmpty()) { Text("SEND TO ${device.name}") }
    }
    Text(status)
}
