package com.edenpractical.ready

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.edenpractical.ready.core.*

enum class MapLaunchResult { OPENED, NO_LOCATION, UNAVAILABLE }

fun openSavedLocation(context:Context,location:SavedLocation):MapLaunchResult {
    val target=LocationMapTarget.uri(location) ?: return MapLaunchResult.NO_LOCATION
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        MapLaunchResult.OPENED
    } catch(_:ActivityNotFoundException) {
        MapLaunchResult.UNAVAILABLE
    } catch(_:SecurityException) {
        MapLaunchResult.UNAVAILABLE
    }
}
