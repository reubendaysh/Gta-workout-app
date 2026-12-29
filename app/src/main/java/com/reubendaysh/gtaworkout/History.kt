package com.reubendaysh.gtaworkout

import org.json.JSONArray
import org.json.JSONObject

// One finished window. Exercise names are saved (not box positions),
// so old history stays correct if you add or reorder exercises later.
data class Entry(val done: Boolean, val time: Long, val names: List<String>)

const val HISTORY_KEPT = 11 // 10 shown, plus a spare for un-completing

fun encode(history: List<Entry>): String = JSONArray(history.map {
    JSONObject().put("done", it.done).put("time", it.time).put("names", JSONArray(it.names))
}).toString()

fun decode(text: String): List<Entry> {
    val all = JSONArray(text)
    return List(all.length()) { i ->
        val item = all.getJSONObject(i)
        val names = item.getJSONArray("names")
        Entry(item.getBoolean("done"), item.getLong("time"), List(names.length()) { names.getString(it) })
    }
}
