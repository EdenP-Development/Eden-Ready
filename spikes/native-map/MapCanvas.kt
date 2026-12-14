package org.edenready.spike

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun MapCanvasProbe() {
    var map by remember { mutableStateOf(fixture()) }
    var view by remember { mutableStateOf(Viewport()) }
    var previous by remember { mutableStateOf<MapState?>(null) }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Text("Synthetic Map Studio — not a validated evacuation plan")
        Row {
            Button(onClick={ previous=map; map=map.move("exit",5.0,0.0) }) { Text("Move exit") }
            Spacer(Modifier.width(8.dp))
            Button(enabled=previous!=null,onClick={previous?.let {map=it};previous=null}) { Text("Undo") }
        }
        Button(onClick={view=Viewport()}) { Text("Reset view") }
        Canvas(Modifier.weight(1f).fillMaxWidth().semantics { contentDescription="Synthetic floor plan. Walls, door, route, exit, rally and equipment." }
            .pointerInput(Unit) { detectTransformGestures { centroid,pan,zoom,_ ->
                view=view.transform(centroid.x.toDouble(),centroid.y.toDouble(),pan.x.toDouble(),pan.y.toDouble(),zoom.toDouble())
            } }) {
            drawRect(Color.White)
            fun pos(p: Point): Offset { val (x,y)=view.screen(p);return Offset(x.toFloat(),y.toFloat()) }
            map.items.forEach { item ->
                val color=when(item.kind){Kind.WALL->Color(0xFF242424);Kind.DOOR->Color(0xFF825B20);Kind.ROUTE->Color(0xFF176A42);else->Color(0xFF333333)}
                if(item.points.size>1) item.points.zipWithNext().forEach { (a,b) ->
                    drawLine(color,pos(a),pos(b),strokeWidth=if(item.kind==Kind.WALL)4f else 2f,
                        pathEffect=if(item.kind==Kind.ROUTE)PathEffect.dashPathEffect(floatArrayOf(6f,3f)) else null)
                } else {
                    drawCircle(color,6f,pos(item.points.first()))
                    drawCircle(Color.White,3f,pos(item.points.first()))
                }
            }
        }
        Text("Synthetic geometry only. No saved plans or safety validation.")
    }
}
