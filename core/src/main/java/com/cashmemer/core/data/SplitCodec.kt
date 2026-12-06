package com.cashmemer.core.data

import com.cashmemer.core.split.ExtrasMode
import com.cashmemer.core.split.ItemShare
import com.cashmemer.core.split.SplitMode
import com.cashmemer.core.split.SplitPerson
import com.cashmemer.core.split.SplitPlan
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores how a bill is split. An empty string means it is not split.
 *
 * Version 2 holds a whole [SplitPlan] (any number of people, any split method). Receipts saved by
 * older versions hold `{"first": amount}` for two customers; those still open and print as before.
 */
object SplitCodec {
    fun encode(plan: SplitPlan?): String {
        if (plan == null) return ""
        return JSONObject()
            .put("v", 2)
            .put("mode", plan.mode.name)
            .put("extras", plan.extras.name)
            .put("people", JSONArray().also { arr ->
                plan.people.forEach { p ->
                    arr.put(
                        JSONObject().put("id", p.id).put("name", p.name).put("shares", p.shares).put("percent", p.percent)
                            .put("exact", p.exact ?: JSONObject.NULL).put("paid", p.paid),
                    )
                }
            })
            .put("items", JSONArray().also { arr ->
                plan.itemShares.forEach { s ->
                    arr.put(JSONObject().put("i", s.itemIndex).put("ids", JSONArray(s.personIds)))
                }
            })
            .toString()
    }

    fun isSplit(json: String): Boolean = json.isNotBlank()

    fun decode(json: String): SplitPlan? {
        if (json.isBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            if (o.optInt("v", 1) >= 2) decodeV2(o) else decodeLegacy(o)
        }.getOrNull()
    }

    private fun decodeV2(o: JSONObject): SplitPlan {
        val people = o.getJSONArray("people").let { arr ->
            (0 until arr.length()).map { i ->
                val p = arr.getJSONObject(i)
                SplitPerson(
                    id = p.getString("id"), name = p.optString("name"),
                    shares = p.optDouble("shares", 1.0), percent = p.optDouble("percent", 0.0),
                    exact = if (p.isNull("exact")) null else p.getDouble("exact"),
                    paid = p.optDouble("paid", 0.0),
                )
            }
        }
        val items = o.optJSONArray("items")?.let { arr ->
            (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                val ids = s.getJSONArray("ids")
                ItemShare(s.getInt("i"), (0 until ids.length()).map { ids.getString(it) })
            }
        }.orEmpty()
        return SplitPlan(
            mode = runCatching { SplitMode.valueOf(o.getString("mode")) }.getOrDefault(SplitMode.EQUAL),
            people = people,
            itemShares = items,
            extras = runCatching { ExtrasMode.valueOf(o.getString("extras")) }.getOrDefault(ExtrasMode.PROPORTIONAL),
        )
    }

    /** `{"first": x}`: Customer 1 pays x and Customer 2 the rest; `{"first": null}`: half each. */
    private fun decodeLegacy(o: JSONObject): SplitPlan {
        val first = if (o.isNull("first")) null else o.optDouble("first")
        return if (first == null) SplitPlan(SplitMode.EQUAL)
        else SplitPlan(SplitMode.EXACT, listOf(SplitPerson("p1", "Customer 1", exact = first), SplitPerson("p2", "Customer 2", exact = null)))
    }
}
