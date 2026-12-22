package dev.phoneagent.core.run

data class Instance(val id: String, val label: String, val userSerial: Long, val clone: Boolean, val activity: String? = null, val userId: Int? = null)

interface InstanceCatalog {
    fun list(packageName: String): List<Instance>
}

const val CLONE_SKIPPED = "分身已跳过："
