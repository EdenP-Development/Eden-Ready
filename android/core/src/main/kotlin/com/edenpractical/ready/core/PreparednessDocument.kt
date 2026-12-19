package com.edenpractical.ready.core

import java.util.Collections

/** Read-only text projection of exactly the reviewed package, not live records.
 * Rendering, pagination, diagrams and native file output are deliberately separate.
 */
object PreparednessDocument {
    data class Field(val label:String,val value:String)
    class Section(val title:String,fields:List<Field>) {
        val fields:List<Field> = Collections.unmodifiableList(ArrayList(fields))
    }
    class Content internal constructor(val sourceSha256:String,sections:List<Section>) {
        val sections:List<Section> = Collections.unmodifiableList(ArrayList(sections))
    }

    fun prepare(reviewed:ReviewedExport):Content {
        val preview=reviewed.preview
        val snapshot=preview.snapshot
        val workspace=snapshot.book.entries.single()
        val sections=mutableListOf<Section>()
        fun section(title:String, build:MutableList<Field>.()->Unit) {
            sections.add(Section(title,mutableListOf<Field>().apply(build)))
        }
        fun MutableList<Field>.field(label:String,value:String) {
            if(value.isNotEmpty())add(Field(label,value))
        }
        val locationNames=snapshot.locations.locations.mapIndexed {i,l->l.id to "Location ${i+1}: ${l.name}"}.toMap()
        val mapNames=snapshot.maps.documents.mapIndexed {i,m->m.id to "Map ${i+1}: ${m.name}"}.toMap()
        section("Preparedness plan") {
            field("Workspace",workspace.name)
            field("Workspace category",workspace.category.name)
            field("Created (UTC)",preview.metadata.createdUtc.toString())
            field("Prepared by",preview.metadata.sourceLabel)
            field("Revision",preview.metadata.revision)
            field("Scope",if(preview.metadata.scope==PortableEnvelope.Scope.WORKSPACE) "Entire workspace" else "Selected emergency plans")
        }
        snapshot.plans.plans.forEachIndexed {index,p->
            section("Plan ${index+1}: ${p.title}") {
                field("Hazard",p.hazard)
                field("Notes",p.notes)
                p.arrangements.sortedBy {it.tier.ordinal}.forEach {field(it.tier.name,it.instructions)}
                field("Primary assembly",p.assembly.primary)
                field("Alternate assembly",p.assembly.alternate)
                field("Accountability coordinator",p.assembly.coordinator)
                field("Accountability procedure",p.assembly.procedure)
                p.links.primaryLocationId?.let {field("Primary location",locationNames.getValue(it))}
                p.links.alternateLocationId?.let {field("Alternate location",locationNames.getValue(it))}
                p.links.mapId?.let {field("Linked map",mapNames.getValue(it))}
                p.contacts.forEachIndexed {i,c->
                    val prefix="Contact ${i+1}"
                    field("$prefix name",c.name)
                    field("$prefix role",c.role)
                    field("$prefix phone",c.phone)
                    field("$prefix email",c.email)
                    field("$prefix responsibility",c.responsibility)
                    field("$prefix backup",c.backup)
                    field("$prefix notes",c.notes)
                }
            }
        }
        snapshot.locations.locations.forEach {l->
            section(locationNames.getValue(l.id)) {
                field("Category",l.category.name)
                field("Address",l.address)
                l.coordinates?.let {field("Latitude",it.latitude.toString());field("Longitude",it.longitude.toString())}
                field("Notes",l.notes)
            }
        }
        snapshot.maps.documents.forEach {m->
            section(mapNames.getValue(m.id)) {
                field("Diagram","Map diagram not included in this text projection.")
            }
        }
        return Content(reviewed.sha256,sections)
    }
}
