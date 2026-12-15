package com.edenpractical.ready.core

import java.util.UUID

/** Pure candidate construction. No persisted state is mutated by preview or remapping. */
object PortableImport {
    data class Snapshot(val book:WorkspaceBook,val plans:PlanCatalog,val maps:MapCatalog,val locations:LocationDirectory)
    data class Preview(val packageId:String,val metadata:PortableEnvelope.Metadata,val snapshot:Snapshot)
    fun preview(raw:ByteArray):Preview {
        val p=PortableEnvelope.decode(raw)
        val sections=p.sections.associate {it.kind to it.payload}
        require(sections.keys==setOf("workspace","plans","maps","locations"))
        val s=Snapshot(WorkspaceCodec.decode(sections.getValue("workspace")),
            PlanCatalogCodec.decode(sections.getValue("plans")),
            MapCatalogCodec.decode(sections.getValue("maps")),
            LocationDirectoryCodec.decode(sections.getValue("locations")))
        val w=s.book.entries.single().id
        require(s.book.selectedId==w)
        require(s.plans.plans.all {it.workspaceId==w} && s.maps.documents.all {it.workspaceId==w} && s.locations.locations.all {it.workspaceId==w})
        val mapIds=s.plans.plans.mapNotNull {it.links.mapId}.toSet()
        val locationIds=s.plans.plans.flatMap {listOfNotNull(it.links.primaryLocationId,it.links.alternateLocationId)}.toSet()
        val actualMaps=s.maps.documents.map {it.id}.toSet()
        val actualLocations=s.locations.locations.map {it.id}.toSet()
        require(actualMaps.containsAll(mapIds) && actualLocations.containsAll(locationIds)) {"Missing linked resources"}
        if(p.metadata.scope==PortableEnvelope.Scope.SELECTED_PLANS) {
            require(s.plans.plans.isNotEmpty() && actualMaps==mapIds && actualLocations==locationIds)
        }
        return Preview(p.id,p.metadata,s)
    }

    /** Revalidate bytes rather than trusting a caller-modified preview. */
    fun independentCopy(raw:ByteArray,existing:Snapshot,newName:String):Snapshot {
        val source=preview(raw).snapshot
        require(existing.book.valid())
        val knownWorkspaces=existing.book.entries.map {it.id}.toSet()
        require(existing.plans.plans.all {it.workspaceId in knownWorkspaces} &&
            existing.maps.documents.all {it.workspaceId in knownWorkspaces} &&
            existing.locations.locations.all {it.workspaceId in knownWorkspaces})
        val used=mutableSetOf<String>()
        fun collect(s:Snapshot) {
            used.addAll(s.book.entries.map {it.id})
            used.addAll(s.plans.plans.map {it.id})
            used.addAll(s.plans.plans.flatMap {it.contacts.map {c->c.id}})
            used.addAll(s.maps.documents.map {it.id})
            used.addAll(s.maps.documents.flatMap {it.elements.map {e->e.id}})
            used.addAll(s.locations.locations.map {it.id})
        }
        collect(existing); collect(source)
        fun fresh():String {
            var id:String
            do {id=UUID.randomUUID().toString()} while(!used.add(id))
            return id
        }
        val w=fresh()
        val old=source.book.entries.single()
        val mapIds=source.maps.documents.associate {it.id to fresh()}
        val locationIds=source.locations.locations.associate {it.id to fresh()}
        val planIds=source.plans.plans.associate {it.id to fresh()}
        val newMaps=source.maps.documents.map {d->MapDocument(mapIds.getValue(d.id),w,d.name,
            d.elements.map {MapElement(fresh(),it.kind,it.points,it.label)})}
        val newLocations=source.locations.locations.map {it.copy(id=locationIds.getValue(it.id),workspaceId=w)}
        val newPlans=source.plans.plans.map {p->EmergencyPlan(planIds.getValue(p.id),w,p.title,p.hazard,p.notes,p.arrangements,
            p.contacts.map {it.copy(id=fresh())},p.assembly,PlanLinks(
                p.links.primaryLocationId?.let {locationIds.getValue(it)},
                p.links.alternateLocationId?.let {locationIds.getValue(it)},
                p.links.mapId?.let {mapIds.getValue(it)}))}
        val book=existing.book.add(newName,old.category,w).let {b->existing.book.selectedId?.let {b.select(it)} ?: b}
        val mapSelection=source.maps.selections[old.id]?.let {mapOf(w to mapIds.getValue(it))}.orEmpty()
        val planSelection=source.plans.selections[old.id]?.let {mapOf(w to planIds.getValue(it))}.orEmpty()
        val result=Snapshot(book,PlanCatalog(existing.plans.plans+newPlans,existing.plans.selections+planSelection),
            MapCatalog(existing.maps.documents+newMaps,existing.maps.selections+mapSelection),
            LocationDirectory(existing.locations.locations+newLocations))
        // Existing LocalStore payload capacity must not be exceeded.
        require(("eden-local\n1\n"+WorkspaceCodec.encode(result.book)).toByteArray(Charsets.UTF_8).size<=65536)
        listOf(PlanCatalogCodec.encode(result.plans),MapCatalogCodec.encode(result.maps),
            LocationDirectoryCodec.encode(result.locations)).forEach {require(("eden-local\n1\n"+it).toByteArray(Charsets.UTF_8).size<=1048576)}
        return result
    }
}
