package com.fkbuddies.app

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import org.json.JSONArray
import org.json.JSONObject

/** Shown only in debug builds. */
@Composable
fun DebugTools(state: JSONObject, version: Int, save: () -> Unit) {
    val tube = state.getJSONObject("tube")
    val drops = tube.getJSONArray("drops")
    Text("TESTING")
    TextButton({
        if (drops.length() < SLOTS) drops.put(JSONObject().put("by", "Mock ${drops.length() + 1}").put("words", listOf("evil", "frog", "lava", "milk", "toaster", "ghost").shuffled().take(3).joinToString(" ")).put("day", today()))
        save()
    }) { Text("MOCK BUDDY DROP (${drops.length()}/$SLOTS)") }
    TextButton({
        val v = JSONArray(listOf(300, -20, 280, 250, 300, 250))
        state.getJSONArray("cards").put(JSONObject().put("n", (9000..9999).random()).put("v", v).put("recipe", "Test: forced defect").put("date", today()))
        save()
    }) { Text("ADD TEST DEFECT CARD") }
    Text("Pattern ${tube.getInt("pattern")}")
    Slider(tube.getInt("pattern").toFloat(), { tube.put("pattern", it.toInt()); save() }, valueRange = 1f..500f)
}
