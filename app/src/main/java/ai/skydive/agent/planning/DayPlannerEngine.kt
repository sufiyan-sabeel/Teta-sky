package ai.skydive.agent.planning

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TaskPriority(val rank: Int, val label: String) {
    HIGH(3, "High"),
    MEDIUM(2, "Medium"),
    LOW(1, "Low");

    companion object {
        fun fromLabel(raw: String?): TaskPriority =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

data class PlannerTask(
    val id: Long,
    val title: String,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueEpochMs: Long? = null,
    val estimatedMinutes: Int = 30,
    val completed: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun isOverdue(nowMs: Long = System.currentTimeMillis()): Boolean =
        !completed && dueEpochMs != null && dueEpochMs < nowMs

    fun isDueToday(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (completed || dueEpochMs == null) return false
        val a = Calendar.getInstance().apply { timeInMillis = nowMs }
        val b = Calendar.getInstance().apply { timeInMillis = dueEpochMs }
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}

/**
 * Deterministic Day Planner inspired by ITACHI's Planner.cs.
 * Pure scheduling & deadline arithmetic — no language model decides what is overdue or due today.
 */
object DayPlannerEngine {
    private const val PREFS = "teta_day_planner_v1"
    private const val KEY = "tasks_json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadAll(context: Context): List<PlannerTask> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        PlannerTask(
                            id = o.getLong("id"),
                            title = o.getString("title"),
                            priority = TaskPriority.fromLabel(o.optString("priority")),
                            dueEpochMs = if (o.isNull("due")) null else o.optLong("due"),
                            estimatedMinutes = o.optInt("est", 30),
                            completed = o.optBoolean("done", false),
                            createdAtMs = o.optLong("created", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAll(context: Context, tasks: List<PlannerTask>) {
        val arr = JSONArray()
        for (t in tasks) {
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("priority", t.priority.name)
                    .put("due", t.dueEpochMs ?: JSONObject.NULL)
                    .put("est", t.estimatedMinutes)
                    .put("done", t.completed)
                    .put("created", t.createdAtMs)
            )
        }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
    }

    fun addTask(
        context: Context,
        title: String,
        priority: TaskPriority = TaskPriority.MEDIUM,
        dueEpochMs: Long? = null,
        estimatedMinutes: Int = 30
    ): PlannerTask? {
        val clean = title.trim()
        if (clean.isEmpty()) return null
        val list = loadAll(context).toMutableList()
        val nextId = (list.maxOfOrNull { it.id } ?: 0L) + 1L
        val task = PlannerTask(
            id = nextId,
            title = clean,
            priority = priority,
            dueEpochMs = dueEpochMs,
            estimatedMinutes = estimatedMinutes.coerceIn(5, 480)
        )
        list.add(task)
        saveAll(context, list)
        return task
    }

    fun setCompleted(context: Context, id: Long, done: Boolean): Boolean {
        val list = loadAll(context).toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx == -1) return false
        list[idx] = list[idx].copy(completed = done)
        saveAll(context, list)
        return true
    }

    fun deleteTask(context: Context, id: Long): Boolean {
        val list = loadAll(context)
        val filtered = list.filterNot { it.id == id }
        if (filtered.size == list.size) return false
        saveAll(context, filtered)
        return true
    }

    /**
     * Pure deterministic ranking: overdue first, then due today, then highest priority.
     */
    fun needsToday(tasks: List<PlannerTask>, nowMs: Long = System.currentTimeMillis()): List<PlannerTask> =
        tasks.filter { !it.completed && (it.isOverdue(nowMs) || it.isDueToday(nowMs) || it.priority == TaskPriority.HIGH) }
            .sortedWith(
                compareByDescending<PlannerTask> { it.isOverdue(nowMs) }
                    .thenByDescending { it.isDueToday(nowMs) }
                    .thenByDescending { it.priority.rank }
                    .thenBy { it.dueEpochMs ?: Long.MAX_VALUE }
            )

    fun buildDailyBriefing(tasks: List<PlannerTask>, nowMs: Long = System.currentTimeMillis()): String {
        val open = tasks.filter { !it.completed }
        val overdue = open.filter { it.isOverdue(nowMs) }
        val today = open.filter { it.isDueToday(nowMs) }
        val fmt = SimpleDateFormat("EEE, MMM d", Locale.US).format(Date(nowMs))
        if (open.isEmpty()) return "Daily Briefing ($fmt): Zero open tasks. You are clear for today."
        return buildString {
            appendLine("Daily Briefing ($fmt): ${open.size} open • ${today.size} due today • ${overdue.size} overdue")
            needsToday(tasks, nowMs).take(5).forEachIndexed { idx, t ->
                val tag = if (t.isOverdue(nowMs)) "OVERDUE" else if (t.isDueToday(nowMs)) "TODAY" else t.priority.label.uppercase(Locale.US)
                appendLine("${idx + 1}. [$tag] ${t.title} (~${t.estimatedMinutes}m)")
            }
        }.trim()
    }
}
