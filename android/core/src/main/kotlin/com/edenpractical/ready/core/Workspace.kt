package com.edenpractical.ready.core

import java.util.UUID
import java.util.Base64

enum class WorkspaceCategory { RESIDENCE, BUSINESS, PROPERTY, OTHER }
data class Workspace(val id: String, val name: String, val category: WorkspaceCategory)
data class WorkspaceBook(val entries: List<Workspace> = emptyList(), val selectedId: String? = null) {
    fun valid(): Boolean = entries.size <= 100 &&
        entries.map { it.id }.toSet().size == entries.size &&
        entries.all { w -> runCatching { UUID.fromString(w.id).toString() == w.id }.getOrDefault(false) &&
            w.name.isNotBlank() && w.name == w.name.trim() && w.name.length <= 80 &&
            w.name.none { it.isISOControl() } } &&
        (if(entries.isEmpty()) selectedId == null else entries.any { it.id == selectedId })
    fun add(name: String, category: WorkspaceCategory, id: String = UUID.randomUUID().toString()): WorkspaceBook {
        return WorkspaceBook(entries + Workspace(id,name.trim(),category),id).also { require(it.valid()) }
    }
    fun select(id: String): WorkspaceBook = copy(selectedId=id).also { require(it.valid()) }
}
object WorkspaceCodec : ValueCodec<WorkspaceBook> {
    override fun encode(value: WorkspaceBook): String {
        require(value.valid())
        val encoder=Base64.getUrlEncoder().withoutPadding()
        return (listOf(value.selectedId ?: "-") + value.entries.map {
            listOf(it.id,it.category.name,encoder.encodeToString(it.name.toByteArray(Charsets.UTF_8))).joinToString("|")
        }).joinToString("\n")
    }
    override fun decode(text: String): WorkspaceBook {
        val lines=text.split('\n')
        require(lines.size in 1..101)
        val entries=lines.drop(1).map { line ->
            val fields=line.split('|')
            require(fields.size==3 && fields[2].length<=432)
            val bytes=Base64.getUrlDecoder().decode(fields[2])
            val name=Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
            Workspace(fields[0],name,WorkspaceCategory.valueOf(fields[1]))
        }
        return WorkspaceBook(entries,lines[0].takeUnless { it=="-" }).also { require(it.valid()); require(encode(it)==text) }
    }
}
