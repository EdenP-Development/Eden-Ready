package com.edenpractical.ready

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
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

@Composable
fun MapStudioCanvas(doc: MapDocument, synthetic: Boolean = false){
    var view by remember(doc.workspaceId, doc.id){mutableStateOf(MapViewport())}
    Text(if (synthetic) "Map Studio — synthetic preview" else "Drawing: ${doc.name}",style=MaterialTheme.typography.titleLarge)
    Text(if (synthetic) "Illustrative geometry only. No map saving or route validation." else "Temporary drawing. Abstract units, not a validated evacuation plan.")
    if (doc.elements.isEmpty()) Text("Blank map — drawing tools coming next.")
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,0.0,1.25)}){Text("Zoom in")}
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,0.0,0.8)}){Text("Zoom out")}
    }
    OutlinedButton(onClick={view=MapViewport()}){Text("Reset view")}
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={view=view.transform(0.0,0.0,-40.0,0.0,1.0)}){Text("Left")}
        OutlinedButton(onClick={view=view.transform(0.0,0.0,40.0,0.0,1.0)}){Text("Right")}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,-40.0,1.0)}){Text("Up")}
        OutlinedButton(onClick={view=view.transform(0.0,0.0,0.0,40.0,1.0)}){Text("Down")}
    }
    Canvas(Modifier.fillMaxWidth().height(320.dp)
        .testTag("map-preview-canvas")
        .semantics{stateDescription="Zoom ${view.scale}; offset ${view.x}, ${view.y}"; contentDescription=if (synthetic) "Synthetic map with walls, door, exit, two routes, assembly point and equipment." else "Map ${doc.name}, ${doc.elements.size} elements."}
        .pointerInput(doc.workspaceId, doc.id){detectTransformGestures{centroid,pan,zoom,_->
            view= view.transform(centroid.x.toDouble()/density,centroid.y.toDouble()/density,
                pan.x.toDouble()/density,pan.y.toDouble()/density,zoom.toDouble())
        }}){
        drawRect(Color(0xFFF8FAF8))
        fun pos(p:MapPoint):Offset{val (x,y)=view.screen(p);return Offset(x.toFloat()*density,y.toFloat()*density)}
        clipRect{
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
                }else{
                    val p=pos(e.points.first());val radius=7f*density
                    when(e.kind){
                        MapKind.EXIT->drawRect(color,Offset(p.x-radius,p.y-radius),Size(radius*2,radius*2))
                        MapKind.RALLY->drawCircle(color,radius,p)
                        else->{drawLine(color,Offset(p.x-radius,p.y),Offset(p.x+radius,p.y),3f*density);drawLine(color,Offset(p.x,p.y-radius),Offset(p.x,p.y+radius),3f*density)}
                    }
                }
            }
        }
    }
    Text("Legend: solid wall • brown door • long-dash primary • short-dash alternate • square exit • circle assembly • cross equipment")
}
