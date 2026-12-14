package org.edenready.spike
import org.json.JSONArray
import org.json.JSONObject

// Experimental version-one interchange; strict known-field parsing.
object MapJson {
    fun encode(map: MapState): String {
        val items = JSONArray()
        map.items.forEach { item ->
            val points = JSONArray()
            item.points.forEach { p -> points.put(JSONArray().put(p.x).put(p.y)) }
            items.put(JSONObject().put("id",item.id).put("kind",item.kind.name.lowercase(java.util.Locale.ROOT)).put("points",points).put("label",item.label))
        }
        return JSONObject().put("version",1).put("items",items).toString().also { require(it.length <= 2000000) }
    }
    fun decode(raw: String): MapState {
        require(raw.length <= 2000000)
        val root = JSONObject(raw)
        require((root.get("version") as? Number)?.toDouble() == 1.0)
        val items = root.getJSONArray("items")
        require(items.length() <= 2000)
        return MapState(List(items.length()) { i ->
            val o=items.getJSONObject(i)
            val kind=Kind.valueOf((o.get("kind") as String).uppercase(java.util.Locale.ROOT))
            require((o.get("kind") as String) == kind.name.lowercase(java.util.Locale.ROOT))
            val points=o.getJSONArray("points")
            require(points.length() in 1..100)
            Item(o.get("id") as String,kind,List(points.length()) { j ->
                val p=points.getJSONArray(j)
                require(p.length()==2)
                Point((p.get(0) as Number).toDouble(),(p.get(1) as Number).toDouble())
            },o.get("label") as String)
        })
    }
}
