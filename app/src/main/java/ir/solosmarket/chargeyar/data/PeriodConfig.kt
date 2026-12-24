package ir.solosmarket.chargeyar.data

import org.json.JSONArray
import org.json.JSONObject

/** Per-category configuration inside a charge period */
data class CatCfg(
    val catId: Long,
    val include: Boolean = true,
    val method: SplitMethod = SplitMethod.UNIT,
    val varMethod: SplitMethod = SplitMethod.UNIT,
    val fixedPct: Int = 50
)

/** Full configuration of a charge period, stored as JSON inside ChargePeriod.configJson */
data class PeriodCfg(
    val cats: List<CatCfg>,
    val baseType: BaseType = BaseType.NONE,
    val baseAmount: Long = 0,
    val adj: Map<Long, Long> = emptyMap()
) {
    fun adjFor(unitId: Long): Long = adj[unitId] ?: 0L

    fun toJson(): String {
        val root = JSONObject()
        val arr = JSONArray()
        cats.forEach { c ->
            val o = JSONObject()
            o.put("id", c.catId)
            o.put("inc", c.include)
            o.put("m", c.method.name)
            o.put("vm", c.varMethod.name)
            o.put("fp", c.fixedPct)
            arr.put(o)
        }
        root.put("cats", arr)
        root.put("baseType", baseType.name)
        root.put("baseAmount", baseAmount)
        val a = JSONObject()
        adj.forEach { (k, v) -> a.put(k.toString(), v) }
        root.put("adj", a)
        return root.toString()
    }

    companion object {
        fun fromJson(s: String?): PeriodCfg {
            if (s.isNullOrBlank()) return PeriodCfg(emptyList())
            return try {
                val root = JSONObject(s)
                val arr = root.optJSONArray("cats") ?: JSONArray()
                val cats = mutableListOf<CatCfg>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    cats.add(
                        CatCfg(
                            catId = o.optLong("id", 0L),
                            include = o.optBoolean("inc", true),
                            method = enumOr(SplitMethod::class.java, o.optString("m", "UNIT"), SplitMethod.UNIT),
                            varMethod = enumOr(SplitMethod::class.java, o.optString("vm", "UNIT"), SplitMethod.UNIT),
                            fixedPct = o.optInt("fp", 50)
                        )
                    )
                }
                val baseType = enumOr(BaseType::class.java, root.optString("baseType", "NONE"), BaseType.NONE)
                val adj = mutableMapOf<Long, Long>()
                val a = root.optJSONObject("adj")
                if (a != null) {
                    val keys = a.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = a.optLong(k, 0L)
                        val id = k.toLongOrNull()
                        if (id != null) adj[id] = v
                    }
                }
                PeriodCfg(cats, baseType, root.optLong("baseAmount", 0L), adj)
            } catch (e: Exception) {
                PeriodCfg(emptyList())
            }
        }

        private inline fun <reified T : Enum<T>> enumOr(cls: Class<T>, name: String, def: T): T =
            try { java.lang.Enum.valueOf(cls, name) } catch (e: Exception) { def }
    }
}
