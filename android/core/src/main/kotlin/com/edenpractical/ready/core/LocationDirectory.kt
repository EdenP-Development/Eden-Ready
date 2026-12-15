package com.edenpractical.ready.core

import java.util.UUID
import java.util.Collections

private fun locationId(s:String)=runCatching {UUID.fromString(s).toString()==s}.getOrDefault(false)
private fun locationText(s:String,max:Int)=s.length<=max && s.none {it.isISOControl() && it!='\n' && it!='\t'}

data class GeoCoordinates(val latitude:Double,val longitude:Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
    }
}
enum class LocationCategory { RESIDENCE, ASSEMBLY, SHELTER, MEDICAL, RELOCATION, RESOURCES, FACILITY, CUSTOM }

/** User-supplied location, not geocoded or verified for safety. */
data class SavedLocation(val id:String,val workspaceId:String,val name:String,
    val category:LocationCategory=LocationCategory.CUSTOM,val address:String="",
    val coordinates:GeoCoordinates?=null,val notes:String="") {
    init {
        require(locationId(id) && locationId(workspaceId))
        require(name.isNotBlank() && name==name.trim() && name.length<=100 && name.none {it.isISOControl()})
        require(locationText(address,500) && locationText(notes,2000))
    }
    val canOpenMap:Boolean get()=coordinates!=null || address.isNotBlank()
}
class LocationDirectory(locations:List<SavedLocation> = emptyList()) {
    val locations:List<SavedLocation> = Collections.unmodifiableList(ArrayList(locations))
    init {
        require(this.locations.size<=500)
        require(this.locations.map {it.id}.distinct().size==this.locations.size)
        require(this.locations.groupingBy {it.workspaceId}.eachCount().values.all {it<=100})
    }
    fun forWorkspace(workspaceId:String)=locations.filter {it.workspaceId==workspaceId}
    fun find(workspaceId:String,id:String)=locations.firstOrNull {it.workspaceId==workspaceId && it.id==id}
    fun create(book:WorkspaceBook,workspaceId:String,name:String,category:LocationCategory=LocationCategory.CUSTOM,
               address:String="",coordinates:GeoCoordinates?=null,notes:String="",id:String=UUID.randomUUID().toString()):LocationDirectory {
        require(book.valid() && book.entries.any {it.id==workspaceId})
        return LocationDirectory(locations+SavedLocation(id,workspaceId,name.trim(),category,address,coordinates,notes))
    }
    fun replace(workspaceId:String,location:SavedLocation):LocationDirectory {
        require(location.workspaceId==workspaceId && find(workspaceId,location.id)!=null)
        return LocationDirectory(locations.map {if(it.id==location.id)location else it})
    }
}
