package com.fkbuddies.app

import android.app.*
import android.content.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

fun today() = LocalDate.now().toString()

class HatchAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("hatch", "Hatching", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, Notification.Builder(context, "hatch").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your tube is cracking").setContentIntent(open).setAutoCancel(true).build())
    }
}

@Composable
fun Tools(context: Context) {
    val prefs = remember { context.getSharedPreferences("vault", 0) }
    fun load(): JSONObject {
        prefs.getString("s", null)?.let { return JSONObject(it) }
        val tube = JSONObject().put("id", UUID.randomUUID().toString()).put("n", 1).put("pattern", (1..500).random()).put("drops", JSONArray())
        val fresh = JSONObject().put("tube", tube).put("inc", JSONArray()).put("cards", JSONArray())
        prefs.edit().putString("s", fresh.toString()).apply()
        return fresh
    }
    var state by remember { mutableStateOf(load()) }
    var version by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    var words by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val clip = LocalClipboardManager.current
    fun save() { prefs.edit().putString("s", state.toString()).apply(); version++ }
    fun send(text: String) {
        clip.setText(AnnotatedString(text))
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send"))
    }
    fun receive(code: String): String = runCatching { addDrop(state, code); save(); "Drop added" }.getOrElse { it.message ?: "Not a valid code" }

    val refresh = version
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(8.dp)) {
        val tube = state.getJSONObject("tube")
        BluetoothPanel(context, name, tube.getString("id")) { receive(it) }
        Text("PLAY APART", style = MaterialTheme.typography.titleLarge)
        Text("1. Send your invite. 2. Your buddy pastes it below, types words and sends the drop code back. 3. Paste that code below. 3 drops per player per day.")
        Button({ send("FBT|" + tube.getString("id")) }) { Text("SEND MY INVITE") }
        OutlinedTextField(input, { input = it }, label = { Text("Paste invite, drop code or backup") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
        val code = input.trim()
        if (code.startsWith("FBT|")) {
            OutlinedTextField(name, { name = it.take(20) }, label = { Text("Your name") }, singleLine = true)
            OutlinedTextField(words, { words = it.take(74) }, label = { Text("Up to 3 words") }, singleLine = true)
            Row { words(words).forEach { Sketch(it, Modifier.size(96.dp).padding(2.dp)) } }
            Button({ send(makeDrop(code, name, words)) }, enabled = words(words).isNotEmpty()) { Text("SEND MY DROP") }
        } else {
            Button({
                if (code.startsWith("FBD|")) {
                    msg = receive(code)
                    if (msg == "Drop added") input = ""
                } else {
                    msg = runCatching {
                        val restored = JSONObject(code)
                        restored.getJSONObject("tube").getJSONArray("drops")
                        restored.getJSONArray("inc"); restored.getJSONArray("cards")
                        state = restored
                        save()
                        input = ""
                        "Backup restored"
                    }.getOrElse { "Not a valid code" }
                }
            }, enabled = code.isNotEmpty()) { Text("ADD DROP / RESTORE BACKUP") }
        }
        Text(msg)
        BuddyList(state, version, { save() }) { send("FBT|" + tube.getString("id")) }
        OutlinedButton({ send(state.toString()) }) { Text("EXPORT BACKUP") }

        Text("VAULT", style = MaterialTheme.typography.titleLarge)
        val cards = state.getJSONArray("cards")
        for (i in cards.length() - 1 downTo 0) {
            val c = cards.getJSONObject(i)
            val v = List(6) { c.getJSONArray("v").getDouble(it).toFloat() }
            val title = speciesName(v, c.getInt("n")) + " (" + rarity(v) + ")"
            val locked = c.optBoolean("fav")
            Text((if (locked) "★ " else "") + title)
            Text(labReport(v), style = MaterialTheme.typography.bodySmall)
            Row {
                TextButton({ send(title + "\n" + labReport(v)) }) { Text("SHARE") }
                TextButton({ c.put("fav", !locked); save() }) { Text(if (locked) "UNLOCK" else "LOCK") }
                TextButton({ cards.remove(i); save() }, enabled = !locked) { Text("DISPOSE") }
            }
        }
    }
}
