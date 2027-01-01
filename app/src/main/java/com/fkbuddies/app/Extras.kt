package com.fkbuddies.app

import android.app.*
import android.content.*
import android.os.Build
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import java.util.zip.CRC32

fun today() = LocalDate.now().toString()

class HubActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    var tools by remember { mutableStateOf(false) }
                    Column(Modifier.safeDrawingPadding()) {
                        TextButton({ tools = !tools }) { Text(if (tools) "BACK TO LAB" else "PAIR • VAULT • BACKUP") }
                        if (tools) Tools(this@HubActivity) else App(this@HubActivity)
                    }
                }
            }
        }
    }

    // Schedule a local alert for each incubating tube when the app is left.
    override fun onStop() {
        super.onStop()
        val saved = getSharedPreferences("vault", 0).getString("s", null) ?: return
        val inc = JSONObject(saved).getJSONArray("inc")
        val alarms = getSystemService(AlarmManager::class.java)
        for (i in 0 until inc.length()) {
            val left = HATCH_MS - inc.getJSONObject(i).optLong("done")
            if (left > 0) alarms.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + left,
                PendingIntent.getBroadcast(this, i, Intent(this, HatchAlarm::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        }
    }
}

class HatchAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("hatch", "Hatching", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, HubActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, Notification.Builder(context, "hatch").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your tube is cracking").setContentIntent(open).setAutoCancel(true).build())
    }
}

private fun checksum(s: String) = CRC32().apply { update(s.toByteArray()) }.value.toString(16)

/** Lab report written on the phone from the stats only, never from the typed words. */
fun labReport(v: List<Float>): String {
    fun pick(x: Float, low: String, mid: String, high: String) = if (x < 96) low else if (x < 160) mid else high
    return "Specimen is " + pick(v[1], "alarmingly thin", "of regrettable but average size", "too large for its jar") +
        " and " + pick(v[0], "suspiciously calm", "prone to twitching", "vibrating through the bench") +
        ". It " + pick(v[4], "wants a hug", "is planning something", "has bitten two interns") +
        pick(v[5], ". Keep dry.", ". It glows when ignored.", ". Parts of it are not touching.")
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
    var name by remember { mutableStateOf("") }
    var words by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val clip = LocalClipboardManager.current
    fun save() { prefs.edit().putString("s", state.toString()).apply(); version++ }
    fun send(text: String) {
        clip.setText(AnnotatedString(text))
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send"))
    }

    val refresh = version
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(8.dp)) {
        val tube = state.getJSONObject("tube")
        Text("PLAY APART", style = MaterialTheme.typography.titleLarge)
        Text("1. Send your invite. 2. Your buddy pastes it below, types words and sends the drop code back. 3. Paste that code below. 3 drops per player per day.")
        Button({ send("FBT|" + tube.getString("id")) }) { Text("SEND MY INVITE") }
        OutlinedTextField(input, { input = it }, label = { Text("Paste invite, drop code or backup") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
        val code = input.trim()
        if (code.startsWith("FBT|")) {
            OutlinedTextField(name, { name = it.take(20) }, label = { Text("Your name") }, singleLine = true)
            OutlinedTextField(words, { words = it.take(74) }, label = { Text("Up to 3 words") }, singleLine = true)
            Button({
                val data = Base64.encodeToString((name.ifBlank { "Buddy" } + "\n" + words(words).joinToString(" ")).toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
                val body = "FBD|" + code.substringAfter("|") + "|" + data
                send(body + "|" + checksum(body))
            }, enabled = words(words).isNotEmpty()) { Text("SEND MY DROP") }
        } else {
            Button({
                msg = runCatching {
                    if (code.startsWith("FBD|")) {
                        val p = code.split("|")
                        val drops = tube.getJSONArray("drops")
                        require(p.size == 4 && checksum(p.take(3).joinToString("|")) == p[3]) { "Code is damaged" }
                        require(p[1] == tube.getString("id")) { "That code is for another tube" }
                        require(drops.length() < SLOTS) { "Tube is full" }
                        require((0 until drops.length()).none { drops.getJSONObject(it).optString("code") == code }) { "Already added" }
                        val (by, w) = String(Base64.decode(p[2], Base64.URL_SAFE)).split("\n", limit = 2)
                        val used = (0 until drops.length()).count {
                            val d = drops.getJSONObject(it)
                            d.optString("day") == today() && d.optString("by").equals(by.trim(), true)
                        }
                        require(used < 3) { "$by has used 3 drops today. Add this code tomorrow." }
                        drops.put(JSONObject().put("by", by.trim()).put("words", w).put("code", code).put("day", today()))
                        save()
                        "Drop added"
                    } else {
                        val restored = JSONObject(code)
                        restored.getJSONObject("tube").getJSONArray("drops")
                        restored.getJSONArray("inc"); restored.getJSONArray("cards")
                        state = restored
                        save()
                        "Backup restored"
                    }
                }.onSuccess { input = "" }.getOrElse { it.message ?: "Not a valid code" }
            }, enabled = code.isNotEmpty()) { Text("ADD DROP / RESTORE BACKUP") }
        }
        Text(msg)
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
