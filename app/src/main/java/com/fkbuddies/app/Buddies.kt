package com.fkbuddies.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import org.json.JSONObject

/** Buddies are kept in the save, so backups include them. */
fun recordBuddy(state: JSONObject, name: String) {
    val all = state.optJSONObject("buddies") ?: JSONObject().also { state.put("buddies", it) }
    val key = name.lowercase()
    val count = all.optJSONObject(key)?.optInt("count") ?: 0
    all.put(key, JSONObject().put("name", name).put("last", today()).put("count", count + 1))
}

@Composable
fun BuddyList(state: JSONObject, version: Int, save: () -> Unit, invite: () -> Unit) {
    Text("BUDDIES", style = MaterialTheme.typography.titleLarge)
    val all = state.optJSONObject("buddies")
    val keys = all?.keys()?.asSequence()?.toList().orEmpty().sortedByDescending { all!!.getJSONObject(it).getString("last") }
    if (keys.isEmpty()) Text("No buddies yet. Anyone whose drop code you add shows up here.")
    keys.forEach { key ->
        val b = all!!.getJSONObject(key)
        Text("${b.getString("name")} • ${b.getInt("count")} drops • last ${b.getString("last")}")
        Row {
            TextButton(invite) { Text("INVITE AGAIN") }
            TextButton({ all.remove(key); save() }) { Text("REMOVE") }
        }
    }
}
