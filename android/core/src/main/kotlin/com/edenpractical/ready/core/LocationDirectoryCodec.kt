package com.edenpractical.ready.core

import java.util.Base64
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

/** Local geographic directory; coordinates are not Map Studio drawing coordinates. */
object LocationDirectoryCodec: ValueCodec<LocationDirectory> {
    private fun enc(s:String)=Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray(Charsets.UTF_8))
    private fun dec(s:String):String {
        val value=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Base64.getUrlDecoder().decode(s))).toString()
        require(enc(value)==s)
        return value
    }
    override fun encode(value:LocationDirectory):String=buildString {
        append("locations-v1")
        for(location in value.locations) {
            append("\nL|").append(location.id).append('|').append(location.workspaceId).append('|')
                .append(enc(location.name)).append('|').append(location.category.name).append('|')
                .append(enc(location.address)).append('|')
                .append(location.coordinates?.latitude?.toString().orEmpty()).append('|')
                .append(location.coordinates?.longitude?.toString().orEmpty()).append('|')
                .append(enc(location.notes))
        }
    }.also { require(it.length<=1048576) }
    override fun decode(text:String):LocationDirectory {
        require(text.length<=1048576)
        val lines=text.split('\n')
        require(lines.first()=="locations-v1" && lines.size<=501)
        return LocationDirectory(lines.drop(1).map { line ->
            val f=line.split('|')
            require(f.size==9 && f[0]=="L")
            require(f[6].isEmpty()==f[7].isEmpty())
            val point=if(f[6].isEmpty()) null else GeoCoordinates(f[6].toDouble(),f[7].toDouble())
            SavedLocation(f[1],f[2],dec(f[3]),LocationCategory.valueOf(f[4]),dec(f[5]),point,dec(f[8]))
        })
    }
    fun same(a:LocationDirectory,b:LocationDirectory)=a.locations==b.locations
}
