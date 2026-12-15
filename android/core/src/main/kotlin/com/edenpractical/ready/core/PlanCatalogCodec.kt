package com.edenpractical.ready.core

import java.util.Base64
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

/** Separate record from maps and workspaces; preserves user-authored text. */
object PlanCatalogCodec: ValueCodec<PlanCatalog> {
    private fun enc(s:String)=Base64.getUrlEncoder().withoutPadding().encodeToString(s.toByteArray(Charsets.UTF_8))
    private fun dec(s:String):String {
        val value=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Base64.getUrlDecoder().decode(s))).toString()
        require(enc(value)==s)
        return value
    }
    override fun encode(value:PlanCatalog):String=buildString {
        append("plans-v1")
        for(p in value.plans) {
            append("\nP|").append(p.id).append('|').append(p.workspaceId).append('|')
                .append(enc(p.title)).append('|').append(enc(p.hazard)).append('|').append(enc(p.notes))
            for(a in p.arrangements.sortedBy { it.tier.ordinal })
                append("\nA|").append(a.tier.name).append('|').append(enc(a.instructions))
            for(c in p.contacts) {
                append("\nC|").append(c.id).append('|').append(enc(c.name)).append('|')
                    .append(enc(c.role)).append('|').append(enc(c.phone)).append('|')
                    .append(enc(c.responsibility)).append('|').append(enc(c.backup)).append('|').append(enc(c.notes))
                if(c.email.isNotEmpty()) append('|').append(enc(c.email))
            }
            if(p.links!=PlanLinks()) {
                append("\nL|").append(p.links.primaryLocationId.orEmpty()).append('|')
                    .append(p.links.alternateLocationId.orEmpty()).append('|').append(p.links.mapId.orEmpty())
            }
            if(p.assembly!=PlanAssembly()) {
                val a=p.assembly
                append("\nG|").append(enc(a.primary)).append('|').append(enc(a.alternate))
                    .append('|').append(enc(a.coordinator)).append('|').append(enc(a.procedure))
            }
        }
        for((w,p) in value.selections.toSortedMap())
            append("\nS|").append(w).append('|').append(p)
    }
    override fun decode(text:String):PlanCatalog {
        require(text.length<=1048576)
        val lines=text.split('\n')
        require(lines.first()=="plans-v1")
        val plans=mutableListOf<EmergencyPlan>()
        val selections=linkedMapOf<String,String>()
        var header:List<String>?=null
        var arrangements=mutableListOf<PlanArrangement>()
        var contacts=mutableListOf<PlanContact>()
        var assembly:PlanAssembly?=null
        var links:PlanLinks?=null
        var selecting=false
        fun flush() {
            val h=header ?: return
            plans.add(EmergencyPlan(h[1],h[2],dec(h[3]),dec(h[4]),dec(h[5]),arrangements,contacts,assembly ?: PlanAssembly(),links ?: PlanLinks()))
            require(plans.size<=200)
            header=null
            arrangements=mutableListOf()
            contacts=mutableListOf()
            assembly=null
            links=null
        }
        for(line in lines.drop(1)) {
            val f=line.split('|')
            when(f.first()) {
                "P" -> { require(!selecting && f.size==6); flush(); header=f }
                "A" -> {
                    require(!selecting && header!=null && f.size==3 && arrangements.size<4)
                    arrangements.add(PlanArrangement(ContingencyTier.valueOf(f[1]),dec(f[2])))
                }
                "C" -> {
                    require(!selecting && header!=null && f.size in 8..9 && contacts.size<100)
                    contacts.add(PlanContact(f[1],dec(f[2]),dec(f[3]),dec(f[4]),dec(f[5]),dec(f[6]),dec(f[7]),if(f.size==9) dec(f[8]) else ""))
                }
                "L" -> {
                    require(!selecting && header!=null && f.size==4 && links==null)
                    links=PlanLinks(f[1].ifEmpty {null},f[2].ifEmpty {null},f[3].ifEmpty {null})
                }
                "G" -> {
                    require(!selecting && header!=null && f.size==5 && assembly==null)
                    assembly=PlanAssembly(dec(f[1]),dec(f[2]),dec(f[3]),dec(f[4]))
                }
                "S" -> {
                    require(f.size==3); flush(); selecting=true
                    require(selections.size<200 && !selections.containsKey(f[1]))
                    selections[f[1]]=f[2]
                }
                else -> error("Unknown plan record")
            }
        }
        flush()
        return PlanCatalog(plans,selections)
    }
    fun same(a:PlanCatalog,b:PlanCatalog)=encode(a)==encode(b)
}
