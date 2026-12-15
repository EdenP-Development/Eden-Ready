package com.edenpractical.ready.core

import java.net.URLEncoder

object ContactActionTarget {
    private fun number(value:String):String? {
        val trimmed=value.trim()
        if(!trimmed.matches(Regex("[+]?[0-9() .-]+"))) return null
        val normalized=trimmed.filter {it in '0'..'9' || it=='+'}
        return normalized.takeIf {it.count {c->c in '0'..'9'} in 1..15}
    }
    fun dial(contact:PlanContact)=number(contact.phone)?.let {"tel:$it"}
    fun sms(contact:PlanContact)=number(contact.phone)?.let {"smsto:$it"}
    fun email(contact:PlanContact):String? {
        val value=contact.email.trim()
        if(!value.matches(Regex("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+"))) return null
        return "mailto:"+URLEncoder.encode(value,"UTF-8").replace("+","%20").replace("%40","@")
    }
}
