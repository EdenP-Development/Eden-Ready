package com.edenpractical.ready

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.edenpractical.ready.core.*
import java.util.UUID

private fun sampleMap(workspaceId:String):MapDocument {
    fun item(kind:MapKind,vararg points:MapPoint)=MapElement(UUID.randomUUID().toString(),kind,points.toList())
    fun p(x:Number,y:Number)=MapPoint(x.toDouble(),y.toDouble())
    return MapDocument(UUID.randomUUID().toString(),workspaceId,"Synthetic drawing",listOf(
        item(MapKind.WALL,p(20,20),p(250,20)),item(MapKind.WALL,p(250,20),p(250,170)),
        item(MapKind.WALL,p(20,20),p(20,170)),item(MapKind.WALL,p(20,170),p(110,170)),
        item(MapKind.WALL,p(150,170),p(250,170)),item(MapKind.DOOR,p(110,170),p(150,170)),
        item(MapKind.EXIT,p(130,180)),item(MapKind.PRIMARY_ROUTE,p(60,60),p(130,60),p(130,165)),
        item(MapKind.ALTERNATE_ROUTE,p(210,70),p(210,140),p(130,140)),
        item(MapKind.RALLY,p(130,220)),item(MapKind.EQUIPMENT,p(220,100))))
}
@Composable
fun MapStudioPreview(workspaceId:String){
    val doc=remember(workspaceId){sampleMap(workspaceId)}
    MapStudioCanvas(doc, synthetic = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapStudioCanvas(doc: MapDocument, synthetic: Boolean = false, persistent: Boolean = false, saving: Boolean = false, onChange: ((MapDocument) -> Unit)? = null){
    var selecting by remember(doc.id,doc.workspaceId) { mutableStateOf(false) }
    var selectedId by remember(doc.id,doc.workspaceId) { mutableStateOf<String?>(null) }
    var activePoint by remember(doc.id,doc.workspaceId,selectedId) { mutableStateOf(0) }
    val selectedElement=doc.elements.firstOrNull { it.id==selectedId }
    var view by remember(doc.workspaceId, doc.id){mutableStateOf(MapViewport())}
    var tool by remember(doc.id, doc.workspaceId) { mutableStateOf<MapKind?>(null) }
    var snap by remember(doc.id, doc.workspaceId) { mutableStateOf(true) }
    var start by remember(doc.id, doc.workspaceId) { mutableStateOf<MapPoint?>(null) }
    var waypoints by remember(doc.id, doc.workspaceId) { mutableStateOf<List<MapPoint>>(emptyList()) }
    var notice by remember(doc.id, doc.workspaceId) { mutableStateOf("") }
    var markerLabel by remember(doc.id, doc.workspaceId, tool) { mutableStateOf("") }
    val currentLabel by rememberUpdatedState(markerLabel)
    val currentDoc by rememberUpdatedState(doc)
    val currentChange by rememberUpdatedState(onChange)
    val drawingActive = tool != null && onChange != null && !synthetic
    val toolName = when(tool) { MapKind.DOOR -> "door"; MapKind.EXIT -> "exit"; MapKind.RALLY -> "assembly point"; MapKind.EQUIPMENT -> "equipment"; MapKind.PRIMARY_ROUTE -> "primary route"; MapKind.ALTERNATE_ROUTE -> "alternate route"; else -> "wall" }
    val markerTool = tool in setOf(MapKind.EXIT, MapKind.RALLY, MapKind.EQUIPMENT)
    val routeTool = tool == MapKind.PRIMARY_ROUTE || tool == MapKind.ALTERNATE_ROUTE
    LaunchedEffect(drawingActive,saving) { if (!drawingActive && !saving) { start = null; waypoints = emptyList(); tool = null } }
    LaunchedEffect(onChange==null,saving) { if(onChange==null && !saving) { selecting=false; selectedId=null } }
    Text(if (synthetic) "Map Studio — synthetic preview" else "Drawing: ${doc.name}",style=MaterialTheme.typography.titleLarge)
    Text(if (synthetic) "Illustrative geometry only. No map saving or route validation." else if(persistent) "Local drawing. Abstract units, not a validated evacuation plan." else "Temporary drawing. Abstract units, not a validated evacuation plan.")
    if (doc.elements.isEmpty()) Text("Blank map")
    if (!synthetic && onChange != null) {
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(selected=!drawingActive && !selecting,onClick={selecting=false;selectedId=null;tool=null;start=null;waypoints=emptyList();notice=""},label={Text("Navigate")})
            FilterChip(selected=tool==MapKind.WALL,onClick={selecting=false;selectedId=null;tool=MapKind.WALL;start=null;waypoints=emptyList();notice=""},label={Text("Draw wall")})
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(selected=tool==MapKind.DOOR,onClick={selecting=false;selectedId=null;tool=MapKind.DOOR;start=null;waypoints=emptyList();notice=""},label={Text("Draw door")})
            FilterChip(selected=tool==MapKind.EXIT,onClick={selecting=false;selectedId=null;tool=MapKind.EXIT;start=null;waypoints=emptyList();notice=""},label={Text("Place exit")})
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(selected=tool==MapKind.RALLY,onClick={selecting=false;selectedId=null;tool=MapKind.RALLY;start=null;waypoints=emptyList();notice=""},label={Text("Assembly point")})
            FilterChip(selected=tool==MapKind.EQUIPMENT,onClick={selecting=false;selectedId=null;tool=MapKind.EQUIPMENT;start=null;waypoints=emptyList();notice=""},label={Text("Equipment")})
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(selected=tool==MapKind.PRIMARY_ROUTE,onClick={selecting=false;selectedId=null;tool=MapKind.PRIMARY_ROUTE;start=null;waypoints=emptyList();notice=""},label={Text("Primary route")})
            FilterChip(selected=tool==MapKind.ALTERNATE_ROUTE,onClick={selecting=false;selectedId=null;tool=MapKind.ALTERNATE_ROUTE;start=null;waypoints=emptyList();notice=""},label={Text("Alternate route")})
        }
        FilterChip(selected=selecting,onClick={tool=null;start=null;waypoints=emptyList();selecting=true;selectedId=null;notice=""},label={Text("Select element")})
        if(selecting) {
            Text(if(selectedElement==null) "Tap an element to select it." else "Selected: " + selectedElement.kind.name.lowercase().replace('_',' '))
            if(selectedElement!=null) {
                val element=selectedElement
                var editLabel by remember(element.id,element.label) { mutableStateOf(element.label) }
                val pointIndex = activePoint.coerceIn(0,element.points.lastIndex)
                fun adjust(dx:Double,dy:Double) {
                    val next=runCatching { currentDoc.movePoint(element.id,pointIndex,dx,dy) }.getOrNull()
                    if(next!=null) { currentChange?.invoke(next); notice="" } else notice="Point adjustment rejected"
                }
                OutlinedTextField(value=editLabel,onValueChange={if(it.length<=100 && it.none { ch->ch.isISOControl() }) editLabel=it},label={Text("Element label")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedButton(enabled=editLabel.trim()!=element.label,onClick={currentChange?.invoke(currentDoc.relabel(element.id,editLabel))}) {Text("Apply label")}
                FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick={ val next=runCatching{currentDoc.move(element.id,-10.0,0.0)}.getOrNull(); if(next!=null) { currentChange?.invoke(next); notice="" } else notice="Element movement rejected" }){Text("Move left")}
                    OutlinedButton(onClick={ val next=runCatching{currentDoc.move(element.id,10.0,0.0)}.getOrNull(); if(next!=null) { currentChange?.invoke(next); notice="" } else notice="Element movement rejected" }){Text("Move right")}
                }
                FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick={ val next=runCatching{currentDoc.move(element.id,0.0,-10.0)}.getOrNull(); if(next!=null) { currentChange?.invoke(next); notice="" } else notice="Element movement rejected" }){Text("Move up")}
                    OutlinedButton(onClick={ val next=runCatching{currentDoc.move(element.id,0.0,10.0)}.getOrNull(); if(next!=null) { currentChange?.invoke(next); notice="" } else notice="Element movement rejected" }){Text("Move down")}
                }
                if(element.points.size>1) {
                    Text("Geometry point ${pointIndex+1} of ${element.points.size}")
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(enabled=pointIndex>0,onClick={activePoint=pointIndex-1}){Text("Previous point")}
                        OutlinedButton(enabled=pointIndex<element.points.lastIndex,onClick={activePoint=pointIndex+1}){Text("Next point")}
                    }
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick={adjust(-10.0,0.0)}){Text("Point left")}
                        OutlinedButton(onClick={adjust(10.0,0.0)}){Text("Point right")}
                    }
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick={adjust(0.0,-10.0)}){Text("Point up")}
                        OutlinedButton(onClick={adjust(0.0,10.0)}){Text("Point down")}
                    }
                }
                if(notice.isNotEmpty()) Text(notice)
                OutlinedButton(onClick={currentChange?.invoke(currentDoc.remove(element.id));selectedId=null;notice=""}){Text("Delete element")}
            }
        }
        if (drawingActive) {
            Row {
                Checkbox(checked=snap,onCheckedChange={snap=it;start=null;waypoints=emptyList();notice=""})
                Text("Snap to grid",modifier=Modifier.padding(top=12.dp))
            }
            Text(if(routeTool) "Tap route waypoints in travel order. ${waypoints.size} points." else if(markerTool) "Tap to place a $toolName marker." else if(start==null) "Tap the first $toolName endpoint." else "Tap the second $toolName endpoint.")
            if (tool == MapKind.DOOR || tool == MapKind.EXIT) Text("Drawing symbols only; openings and exit usability are not verified.")
            if (tool == MapKind.RALLY || tool == MapKind.EQUIPMENT) {
                OutlinedTextField(value=markerLabel,onValueChange={ if(it.length<=100 && it.none { ch -> ch.isISOControl() }) markerLabel=it },label={Text("Marker label (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                if(tool==MapKind.EQUIPMENT) {
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick={markerLabel="Fire extinguisher"}){Text("Extinguisher")}
                        TextButton(onClick={markerLabel="First aid"}){Text("First aid")}
                        TextButton(onClick={markerLabel="AED"}){Text("AED")}
                    }
                    TextButton(onClick={markerLabel="Alarm"}){Text("Alarm")}
                }
                Text("User-placed markers; locations and suitability are not verified.")
            }
            if (routeTool) {
                Text("User-authored route; verify actual passage and safety independently.")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Button(enabled=waypoints.size>=2,onClick={
                        val next=RoutePlacement.complete(currentDoc,tool ?: MapKind.PRIMARY_ROUTE,waypoints)
                        if(next==null) notice="Cannot add route" else { currentChange?.invoke(next);waypoints=emptyList();notice="Route added" }
                    }) { Text("Finish route") }
                    OutlinedButton(enabled=waypoints.isNotEmpty(),onClick={waypoints=waypoints.dropLast(1);notice=""}) {Text("Remove point")}
                }
            }
            OutlinedButton(onClick={start=null;waypoints=emptyList();notice="Placement cancelled"},enabled=start!=null || waypoints.isNotEmpty()){Text("Cancel $toolName")}
            if(notice.isNotEmpty()) Text(notice)
        }
    }
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,0.0,1.25)}){Text("Zoom in")}
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,0.0,0.8)}){Text("Zoom out")}
    }
    OutlinedButton(onClick={view=MapViewport()}){Text("Reset view")}
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={view=view.transform(0.0,0.0,-40.0,0.0,1.0)}){Text("Left")}
        OutlinedButton(onClick={view=view.transform(0.0,0.0,40.0,0.0,1.0)}){Text("Right")}
    }
    FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,-40.0,1.0)}){Text("Up")}
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,40.0,1.0)}){Text("Down")}
    }
    Canvas(Modifier.fillMaxWidth().height(320.dp)
        .testTag("map-preview-canvas")
        .semantics{stateDescription="Zoom ${view.scale}; offset ${view.x}, ${view.y}"; contentDescription=if (synthetic) "Synthetic map with walls, door, exit, two routes, assembly point and equipment." else "Map ${doc.name}, ${doc.elements.size} elements."}
        .pointerInput(doc.workspaceId, doc.id, drawingActive, tool, snap, selecting, saving){
            if(saving) { detectTapGestures { } } else if(selecting) detectTapGestures { tap ->
                val point=WallPlacement.point(view,tap.x.toDouble()/density,tap.y.toDouble()/density,false)
                selectedId=point?.let { MapHitTest.nearest(currentDoc,it,16.0/view.scale)?.id }
            } else if(drawingActive) detectTapGestures { tap ->
                val change = currentChange
                if (change != null) {
                    val point = WallPlacement.point(view,tap.x.toDouble()/density,tap.y.toDouble()/density,snap)
                    val first = start
                    when {
                        point == null -> notice = "Point outside drawing bounds"
                        routeTool -> {
                            val next=RoutePlacement.append(waypoints,point)
                            if(next==null) notice="Choose a different point; maximum 100 points" else {waypoints=next;notice=""}
                        }
                        markerTool -> {
                            val kind = tool ?: MapKind.EXIT
                            val label = if(kind == MapKind.EXIT) "" else currentLabel
                            val next = WallPlacement.place(currentDoc, kind, listOf(point), label=label)
                            if(next == null) notice = "Cannot add marker"
                            else { change(next); notice = if(kind==MapKind.EXIT) "Exit added" else "Marker added" }
                        }
                        first == null -> { start = point; notice = "" }
                        else -> {
                            val kind = tool ?: MapKind.WALL
                            val next = WallPlacement.place(currentDoc, kind, listOf(first, point))
                            if(next == null) notice = "Choose a different valid endpoint"
                            else { change(next); start = null; notice = if(kind==MapKind.DOOR) "Door added" else "Wall added" }
                        }
                    }
                }
            } else detectTransformGestures{centroid,pan,zoom,_->
            view= view.transform(centroid.x.toDouble()/density,centroid.y.toDouble()/density,
                pan.x.toDouble()/density,pan.y.toDouble()/density,zoom.toDouble())
        }}){
        drawRect(Color(0xFFF8FAF8))
        fun pos(p:MapPoint):Offset{val (x,y)=view.screen(p);return Offset(x.toFloat()*density,y.toFloat()*density)}
        clipRect{
            if (drawingActive && snap) {
                val step = 10.0 * view.scale * density
                if (step >= 8.0) {
                    var x = ((view.x * density % step + step) % step).toFloat()
                    while (x < size.width) { drawLine(Color(0xFFDFE8DF),Offset(x,0f),Offset(x,size.height)); x += step.toFloat() }
                    var y = ((view.y * density % step + step) % step).toFloat()
                    while (y < size.height) { drawLine(Color(0xFFDFE8DF),Offset(0f,y),Offset(size.width,y)); y += step.toFloat() }
                }
            }
            doc.elements.forEach{e->
                val color=when(e.kind){
                    MapKind.WALL->Color(0xFF263238);MapKind.DOOR->Color(0xFF795548)
                    MapKind.PRIMARY_ROUTE->Color(0xFF176A42);MapKind.ALTERNATE_ROUTE->Color(0xFF946100)
                    MapKind.EXIT->Color(0xFF176A42);MapKind.RALLY->Color(0xFF245D91);MapKind.EQUIPMENT->Color(0xFFB3261E)
                }
                if(e.points.size>1){
                    val dash=when(e.kind){
                        MapKind.PRIMARY_ROUTE->PathEffect.dashPathEffect(floatArrayOf(12f*density,6f*density))
                        MapKind.ALTERNATE_ROUTE->PathEffect.dashPathEffect(floatArrayOf(3f*density,6f*density))
                        else->null
                    }
                    e.points.zipWithNext().forEach{(a,b)->drawLine(color,pos(a),pos(b),strokeWidth=(if(e.kind==MapKind.WALL)4f else 2f)*density,pathEffect=dash)}
                    if(e.kind==MapKind.PRIMARY_ROUTE || e.kind==MapKind.ALTERNATE_ROUTE){
                        val end=pos(e.points.last()); val delta=end-pos(e.points[e.points.lastIndex-1]); val length=delta.getDistance()
                        if(length>=10f*density){
                            val unit=delta/length; val side=Offset(-unit.y,unit.x); val base=end-unit*(8f*density)
                            drawLine(color,end,base+side*(4f*density),2f*density)
                            drawLine(color,end,base-side*(4f*density),2f*density)
                        }
                    }
                }else{
                    val p=pos(e.points.first());val radius=7f*density
                    when(e.kind){
                        MapKind.EXIT->drawRect(color,Offset(p.x-radius,p.y-radius),Size(radius*2,radius*2))
                        MapKind.RALLY->drawCircle(color,radius,p)
                        else->{drawLine(color,Offset(p.x-radius,p.y),Offset(p.x+radius,p.y),3f*density);drawLine(color,Offset(p.x,p.y-radius),Offset(p.x,p.y+radius),3f*density)}
                    }
                }
            }
            if(selecting) selectedElement?.let { e ->
                val highlight=Color(0xFF245D91)
                e.points.zipWithNext().forEach { (a,b)->drawLine(highlight,pos(a),pos(b),strokeWidth=6f*density,alpha=0.45f) }
                e.points.forEachIndexed { index,p ->
                    drawCircle(highlight,(if(index==activePoint) 8f else 5f)*density,pos(p))
                    if(index==activePoint) drawCircle(Color.White,3f*density,pos(p))
                }
            }
            if (drawingActive && routeTool) {
                val color=if(tool==MapKind.PRIMARY_ROUTE) Color(0xFF176A42) else Color(0xFF946100)
                waypoints.zipWithNext().forEach { (a,b)->drawLine(color,pos(a),pos(b),strokeWidth=2f*density) }
                waypoints.forEach { drawCircle(color,4f*density,pos(it)) }
            }
            if (drawingActive) start?.let { drawCircle(Color(0xFF176A42),6f*density,pos(it)) }
        }
    }
    if (!synthetic) doc.elements.filter { it.kind == MapKind.RALLY || it.kind == MapKind.EQUIPMENT }.forEach { marker ->
        Text((if(marker.kind == MapKind.RALLY) "Assembly point" else "Equipment") + if(marker.label.isBlank()) "" else ": " + marker.label)
    }
    Text("Legend: solid wall • brown door • long-dash primary • short-dash alternate • square exit • circle assembly • cross equipment")
}
