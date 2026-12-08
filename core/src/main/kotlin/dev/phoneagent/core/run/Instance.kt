package dev.phoneagent.core.run

data class Instance(val id: String, val label: String, val userSerial: Long, val clone: Boolean, val activity: String? = null)

interface InstanceCatalog {
    fun list(packageName: String): List<Instance>
}
