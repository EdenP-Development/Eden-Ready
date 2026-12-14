package com.edenpractical.ready.core

import java.util.Base64
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

object MapCatalogCodec : ValueCodec<MapCatalog> {
    private fun enc(s:String)=Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray(Charsets.UTF_8))
    private fun dec(s:String):String {
        val value=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Base64.getUrlDecoder().decode(s))).toString()
        require(enc(value)==s)
        return value
    }
    override fun encode(value:MapCatalog):String = buildString {
        append("maps-v1")
        for(doc in value.documents) {
            append("\nM|").append(doc.id).append('|').append(doc.workspaceId).append('|').append(enc(doc.name))
            for(e in doc.elements) {
                append("\nE|").append(e.id).append('|').append(e.kind.name).append('|').append(enc(e.label)).append('|')
                append(e.points.joinToString(";"){it.x.toString()+","+it.y.toString()})
            }
        }
        for((workspace,map) in value.selections.toSortedMap())
            append("\nS|").append(workspace).append('|').append(map)
    }
    override fun decode(text:String):MapCatalog {
        require(text.length<=1048576)
        val lines=text.split('\n')
        require(lines.first()=="maps-v1")
        val docs=mutableListOf<MapDocument>()
        val selections=linkedMapOf<String,String>()
        var header:List<String>?=null
        var elements=mutableListOf<MapElement>()
        var count=0
        var selecting=false
        fun flush() {
            val h=header ?: return
            docs.add(MapDocument(h[1],h[2],dec(h[3]),elements))
            require(docs.size<=200)
            header=null
            elements=mutableListOf()
            count=0
        }
        for(line in lines.drop(1)) {
            val f=line.split('|')
            when(f.first()) {
                "M" -> { require(!selecting && f.size==4); flush(); header=f }
                "E" -> {
                    require(!selecting && header!=null && f.size==5 && elements.size<2000)
                    val raw=f[4].split(';',limit=101)
                    require(raw.size<=100)
                    val points=raw.map {
                        val p=it.split(',')
                        require(p.size==2)
                        MapPoint(p[0].toDouble(),p[1].toDouble())
                    }
                    count+=points.size
                    require(count<=20000)
                    elements.add(MapElement(f[1],MapKind.valueOf(f[2]),points,dec(f[3])))
                }
                "S" -> {
                    require(f.size==3)
                    flush()
                    selecting=true
                    require(selections.size<200 && !selections.containsKey(f[1]))
                    selections[f[1]]=f[2]
                }
                else -> error("Unknown map record")
            }
        }
        flush()
        return MapCatalog(docs,selections)
    }
    fun same(a:MapCatalog,b:MapCatalog)=encode(a)==encode(b)
}
