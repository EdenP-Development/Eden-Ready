package com.edenpractical.ready.core

import java.net.URLEncoder

/** Only constructs geo URIs from validated coordinates or encoded address text. */
object LocationMapTarget {
    private fun encode(text:String)=URLEncoder.encode(text,"UTF-8").replace("+","%20")
    fun uri(location:SavedLocation):String? {
        val point=location.coordinates
        if(point!=null) {
            val lat=java.math.BigDecimal.valueOf(point.latitude).toPlainString()
            val lon=java.math.BigDecimal.valueOf(point.longitude).toPlainString()
            return "geo:$lat,$lon?q="+encode("$lat,$lon (${location.name})")
        }
        val address=location.address.trim()
        return if(address.isBlank()) null else "geo:0,0?q="+encode(address)
    }
}
