package com.edenpractical.ready.core

import java.util.UUID
import java.util.Collections

private fun planId(value:String)=runCatching { UUID.fromString(value).toString()==value }.getOrDefault(false)
private fun planText(value:String,max:Int)=value.length<=max && value.none { it.isISOControl() && it!='\n' && it!='\t' }
enum class ContingencyTier { PRIMARY, ALTERNATE, CONTINGENCY, EMERGENCY }

/** User-authored arrangements; no automatic safety or compliance assessment. */
data class PlanArrangement(val tier:ContingencyTier,val instructions:String="") {
    init { require(planText(instructions,4000)) }
}
class EmergencyPlan(val id:String,val workspaceId:String,val title:String,
                    val hazard:String="",val notes:String="",
                    arrangements:List<PlanArrangement> = emptyList()) {
    val arrangements:List<PlanArrangement> = Collections.unmodifiableList(ArrayList(arrangements))
    init {
        require(planId(id) && planId(workspaceId))
        require(title.isNotBlank() && title==title.trim() && title.length<=80 && title.none { it.isISOControl() })
        require(hazard.length<=100 && hazard.none { it.isISOControl() })
        require(planText(notes,8000))
        require(this.arrangements.size<=4 && this.arrangements.map { it.tier }.distinct().size==this.arrangements.size)
    }
    fun edit(title:String,hazard:String,notes:String)=EmergencyPlan(id,workspaceId,title.trim(),hazard.trim(),notes,arrangements)
    fun arrange(tier:ContingencyTier,instructions:String)=EmergencyPlan(id,workspaceId,title,hazard,notes,
        (arrangements.filterNot { it.tier==tier }+PlanArrangement(tier,instructions)).sortedBy { it.tier.ordinal })
}
class PlanCatalog(plans:List<EmergencyPlan> = emptyList(),selections:Map<String,String> = emptyMap()) {
    val plans:List<EmergencyPlan> = Collections.unmodifiableList(ArrayList(plans))
    val selections:Map<String,String> = Collections.unmodifiableMap(LinkedHashMap(selections))
    init {
        require(this.plans.size<=200 && this.plans.map { it.id }.distinct().size==this.plans.size)
        require(this.plans.groupingBy { it.workspaceId }.eachCount().values.all { it<=20 })
        require(this.selections.all { (w,p)->this.plans.any { it.workspaceId==w && it.id==p } })
    }
    fun forWorkspace(workspaceId:String)=plans.filter { it.workspaceId==workspaceId }
    fun selected(workspaceId:String)=forWorkspace(workspaceId).firstOrNull { it.id==selections[workspaceId] }
    fun create(book:WorkspaceBook,workspaceId:String,title:String,id:String=UUID.randomUUID().toString()):PlanCatalog {
        require(book.valid() && book.entries.any { it.id==workspaceId })
        return PlanCatalog(plans+EmergencyPlan(id,workspaceId,title.trim()),selections+(workspaceId to id))
    }
    fun select(workspaceId:String,id:String):PlanCatalog {
        require(forWorkspace(workspaceId).any { it.id==id })
        return PlanCatalog(plans,selections+(workspaceId to id))
    }
    fun replace(workspaceId:String,plan:EmergencyPlan):PlanCatalog {
        require(plan.workspaceId==workspaceId && forWorkspace(workspaceId).any { it.id==plan.id })
        return PlanCatalog(plans.map { if(it.id==plan.id) plan else it },selections)
    }
}
