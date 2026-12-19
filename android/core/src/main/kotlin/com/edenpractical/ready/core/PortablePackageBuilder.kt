package com.edenpractical.ready.core

/** Read-only export snapshot. No storage writes or implicit disclosure of other workspaces. */
object PortablePackageBuilder {
    fun build(id:String,metadata:PortableEnvelope.Metadata,workspaceId:String,
              book:WorkspaceBook,plans:PlanCatalog,maps:MapCatalog,locations:LocationDirectory,
              selectedPlanIds:Set<String> = emptySet()):PortableEnvelope.Package {
        require(book.valid())
        val workspace=book.entries.singleOrNull {it.id==workspaceId} ?: error("Unknown workspace")
        val localPlans=plans.forWorkspace(workspaceId)
        val chosen=when(metadata.scope) {
            PortableEnvelope.Scope.SELECTED_PLANS -> {
                require(selectedPlanIds.isNotEmpty() && selectedPlanIds.all {id->localPlans.any {it.id==id}})
                localPlans.filter {it.id in selectedPlanIds}
            }
            PortableEnvelope.Scope.WORKSPACE -> {
                require(selectedPlanIds.isEmpty())
                localPlans
            }
        }
        val mapIds=chosen.mapNotNull {it.links.mapId}.toSet()
        val locationIds=chosen.flatMap {listOfNotNull(it.links.primaryLocationId,it.links.alternateLocationId)}.toSet()
        val localMaps=maps.forWorkspace(workspaceId)
        val localLocations=locations.forWorkspace(workspaceId)
        require(mapIds.all {id->localMaps.any {it.id==id}}) {"Linked map unavailable"}
        require(locationIds.all {id->localLocations.any {it.id==id}}) {"Linked location unavailable"}
        val all=metadata.scope==PortableEnvelope.Scope.WORKSPACE
        val includedMaps=localMaps.filter {all || it.id in mapIds}
        val includedLocations=localLocations.filter {all || it.id in locationIds}
        val planSelection=plans.selections.filter { (w,id)->w==workspaceId && chosen.any {it.id==id}}
        val mapSelection=maps.selections.filter { (w,id)->w==workspaceId && includedMaps.any {it.id==id}}
        val sections=listOf(
            PortableEnvelope.Section("workspace",WorkspaceCodec.encode(WorkspaceBook(listOf(workspace),workspaceId))),
            PortableEnvelope.Section("plans",PlanCatalogCodec.encode(PlanCatalog(chosen,planSelection))),
            PortableEnvelope.Section("maps",MapCatalogCodec.encode(MapCatalog(includedMaps,mapSelection))),
            PortableEnvelope.Section("locations",LocationDirectoryCodec.encode(LocationDirectory(includedLocations)))
        )
        val result=PortableEnvelope.Package(id,sections,metadata)
        PortableEnvelope.encode(result) // enforce envelope bounds before presenting a candidate
        return result
    }
}
