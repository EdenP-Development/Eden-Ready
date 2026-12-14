package org.edenready.spike
import org.junit.Test
import java.io.File
class MapJsonTest {
    @Test fun browserFixtureRoundTrip() {
        val input = checkNotNull(javaClass.getResourceAsStream("/interchange.json")).bufferedReader().use { it.readText() }
        val map = MapJson.decode(input)
        check(map.items.size==6)
        check(MapJson.decode(MapJson.encode(map))==map)
        check(map.items.any { it.label=="Assembly & <test> 🥔" })
        check(runCatching { MapJson.decode(input.replace("\"version\":1","\"version\":2")) }.isFailure)
        check(runCatching { MapJson.decode(input.replace("[10,20]","[\"10\",20]")) }.isFailure)
        val output=System.getProperty("eden.interchange.output")
        if(output!=null) File(output).writeText(MapJson.encode(map))
    }
}
