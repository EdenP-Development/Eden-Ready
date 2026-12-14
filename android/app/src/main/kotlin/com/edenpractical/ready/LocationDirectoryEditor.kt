package com.edenpractical.ready

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*

@Composable
fun LocationDirectoryEditor(book:WorkspaceBook,workspaceId:String,directory:LocationDirectory,
                            writable:Boolean,persistent:Boolean,onSave:(LocationDirectory,()->Unit)->Unit) {
    var selectedId by remember(workspaceId){mutableStateOf<String?>(null)}
    val selected=selectedId?.let {directory.find(workspaceId,it)}
    val items=directory.forWorkspace(workspaceId)
    val context=LocalContext.current
    var mapMessage by remember(workspaceId){mutableStateOf("")}
    if(mapMessage.isNotEmpty()) Text(mapMessage)
    Text("Saved geographic locations",style=MaterialTheme.typography.titleLarge)
    Text(if(persistent) "Stored locally. Locations are user supplied, not verified." else "Temporary locations — not saved when the app closes.")
    if(items.isEmpty()) Text("No geographic locations in this workspace.")
    items.forEach { location ->
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(location.name,style=MaterialTheme.typography.titleMedium)
                Text(location.category.name.lowercase().replaceFirstChar {it.uppercase()})
                if(location.address.isNotBlank()) Text(location.address)
                location.coordinates?.let {Text("${it.latitude}, ${it.longitude}")}
                TextButton(onClick={
                    mapMessage=when(openSavedLocation(context,location)) {
                        MapLaunchResult.OPENED -> ""
                        MapLaunchResult.NO_LOCATION -> "Add an address or coordinate pair first."
                        MapLaunchResult.UNAVAILABLE -> "No compatible map app available. Your saved location remains accessible here."
                    }
                },enabled=location.canOpenMap){Text("Open in Maps")}
                TextButton(onClick={selectedId=location.id},enabled=writable){Text("Edit location")}
            }
        }
    }
    if(selected!=null) OutlinedButton(onClick={selectedId=null}){Text("Add another location")}
    var name by remember(workspaceId,selected){mutableStateOf(selected?.name.orEmpty())}
    var address by remember(workspaceId,selected){mutableStateOf(selected?.address.orEmpty())}
    var latitude by remember(workspaceId,selected){mutableStateOf(selected?.coordinates?.latitude?.toString().orEmpty())}
    var longitude by remember(workspaceId,selected){mutableStateOf(selected?.coordinates?.longitude?.toString().orEmpty())}
    var notes by remember(workspaceId,selected){mutableStateOf(selected?.notes.orEmpty())}
    var category by remember(workspaceId,selected){mutableStateOf(selected?.category ?: LocationCategory.CUSTOM)}
    var menu by remember {mutableStateOf(false)}
    Text(if(selected==null)"Add geographic location" else "Edit geographic location",style=MaterialTheme.typography.titleMedium)
    OutlinedTextField(name,{if(it.length<=100)name=it},label={Text("Location name")},enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
    Box {
        OutlinedButton(onClick={menu=true},enabled=writable){Text("Category: "+category.name.lowercase())}
        DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
            LocationCategory.entries.forEach { option ->
                DropdownMenuItem(text={Text(option.name.lowercase().replaceFirstChar {it.uppercase()})},
                    onClick={category=option;menu=false})
            }
        }
    }
    OutlinedTextField(address,{if(it.length<=500)address=it},label={Text("Street address")},enabled=writable,modifier=Modifier.fillMaxWidth())
    Text("Optional decimal coordinates. Enter both values or leave both blank.")
    OutlinedTextField(latitude,{if(it.length<=32)latitude=it},label={Text("Latitude")},enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(longitude,{if(it.length<=32)longitude=it},label={Text("Longitude")},enabled=writable,singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(notes,{if(it.length<=2000)notes=it},label={Text("Location notes")},enabled=writable,minLines=2,modifier=Modifier.fillMaxWidth())
    val point=runCatching {GeoCoordinates(latitude.trim().toDouble(),longitude.trim().toDouble())}.getOrNull()
    val coordinatesValid=(latitude.isBlank() && longitude.isBlank()) || point!=null
    if(!coordinatesValid) Text("Enter a valid latitude and longitude pair.",color=MaterialTheme.colorScheme.error)
    val next=remember(directory,selected,name,address,latitude,longitude,notes,category) {
        if(!coordinatesValid) null else runCatching {
            if(selected==null) directory.create(book,workspaceId,name,category,address,point,notes)
            else directory.replace(workspaceId,selected.copy(name=name.trim(),category=category,address=address,coordinates=point,notes=notes))
        }.getOrNull()
    }
    Button(onClick={next?.let {candidate->onSave(candidate){
        selectedId=null;name="";address="";latitude="";longitude="";notes="";category=LocationCategory.CUSTOM
    }}},enabled=writable && next!=null && !LocationDirectoryCodec.same(directory,next)) {
        Text(if(selected==null)"Create location" else "Save location")
    }
}
