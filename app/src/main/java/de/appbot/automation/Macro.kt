package de.appbot.automation

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ActionType {
    LAUNCH_APP, CLICK_TEXT, TYPE_TEXT, TAP, SWIPE, WAIT, BACK,
    RECORDED_CLICK
}

data class MacroAction(
    val type: ActionType,
    val value: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val durationMs: Long = 400L,
    val packageName: String = "",
    val viewId: String = ""
)

data class Macro(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val enabled: Boolean = true,
    val actions: List<MacroAction> = emptyList()
)

object MacroStore {
    private const val PREFS = "appbot_local"
    private const val KEY_MACROS = "macros"

    fun load(context: Context): List<Macro> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MACROS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                val steps = item.optJSONArray("actions") ?: JSONArray()
                val actions = (0 until steps.length()).map { j ->
                    val step = steps.getJSONObject(j)
                    MacroAction(
                        type = ActionType.valueOf(step.getString("type")),
                        value = step.optString("value"),
                        x = step.optDouble("x").toFloat(),
                        y = step.optDouble("y").toFloat(),
                        x2 = step.optDouble("x2").toFloat(),
                        y2 = step.optDouble("y2").toFloat(),
                        durationMs = step.optLong("durationMs", 400L),
                        packageName = step.optString("packageName"),
                        viewId = step.optString("viewId")
                    )
                }
                Macro(item.getString("id"), item.getString("name"),
                    item.optBoolean("enabled", true), actions)
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, macros: List<Macro>) {
        val array = JSONArray()
        macros.forEach { macro ->
            val item = JSONObject().put("id", macro.id).put("name", macro.name)
                .put("enabled", macro.enabled)
            val steps = JSONArray()
            macro.actions.forEach { action ->
                steps.put(JSONObject()
                    .put("type", action.type.name).put("value", action.value)
                    .put("x", action.x).put("y", action.y)
                    .put("x2", action.x2).put("y2", action.y2)
                    .put("durationMs", action.durationMs)
                    .put("packageName", action.packageName)
                    .put("viewId", action.viewId))
            }
            item.put("actions", steps)
            array.put(item)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MACROS, array.toString()).apply()
    }
}
