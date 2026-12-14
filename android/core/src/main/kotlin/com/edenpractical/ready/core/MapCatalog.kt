package com.edenpractical.ready.core

import java.util.UUID
import java.util.Collections

/** In-memory catalog; persistence and deletion recovery are separate acceptance gates. */
class MapCatalog(documents: List<MapDocument> = emptyList(), selections: Map<String,String> = emptyMap()) {
    val documents: List<MapDocument> = Collections.unmodifiableList(ArrayList(documents))
    val selections: Map<String,String> = Collections.unmodifiableMap(LinkedHashMap(selections))
    init {
        require(this.documents.size <= 200)
        require(this.documents.map { it.id }.toSet().size == this.documents.size)
        require(this.documents.groupingBy { it.workspaceId }.eachCount().values.all { it <= 20 })
        require(this.selections.all { (workspace,map) -> this.documents.any { it.workspaceId==workspace && it.id==map } })
    }
    fun forWorkspace(workspaceId:String): List<MapDocument> = documents.filter { it.workspaceId==workspaceId }
    fun selected(workspaceId:String): MapDocument? = forWorkspace(workspaceId).firstOrNull { it.id==selections[workspaceId] }
    fun create(workspaces:WorkspaceBook, workspaceId:String, name:String, id:String=UUID.randomUUID().toString()):MapCatalog {
        require(workspaces.valid() && workspaces.entries.any { it.id==workspaceId })
        val map=MapDocument(id,workspaceId,name.trim())
        return MapCatalog(documents+map,selections+(workspaceId to id))
    }
    fun select(workspaceId:String,mapId:String):MapCatalog {
        require(documents.any { it.workspaceId==workspaceId && it.id==mapId })
        return MapCatalog(documents,selections+(workspaceId to mapId))
    }
    fun replace(workspaceId:String,document:MapDocument):MapCatalog {
        require(document.workspaceId==workspaceId && documents.any { it.workspaceId==workspaceId && it.id==document.id })
        return MapCatalog(documents.map { if(it.id==document.id) document else it },selections)
    }
    fun rename(workspaceId:String,mapId:String,name:String):MapCatalog {
        val current=forWorkspace(workspaceId).firstOrNull { it.id==mapId } ?: error("Unknown map")
        return replace(workspaceId,MapDocument(current.id,current.workspaceId,name.trim(),current.elements))
    }
}
