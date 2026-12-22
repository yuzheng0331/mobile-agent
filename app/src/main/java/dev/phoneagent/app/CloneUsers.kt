package dev.phoneagent.app

/** Pure OEM hints and shell user-list parsing; IDs are user IDs, never user serial numbers. */
object CloneUsers {
    data class User(val id: Int, val name: String = "", val type: String = "")

    fun merge(users: List<User>): List<User> = users.groupBy { it.id }.map { (id, records) ->
        User(id, records.firstOrNull { it.name.isNotBlank() }?.name.orEmpty(),
            records.firstOrNull { it.type.isNotBlank() }?.type.orEmpty())
    }

    fun vendorId(manufacturer: String, brand: String): Int? {
        val vendor = "$manufacturer $brand".lowercase()
        return when {
            listOf("huawei", "honor").any(vendor::contains) -> 128
            "samsung" in vendor -> 95
            listOf("xiaomi", "redmi", "poco", "oppo", "oneplus", "realme", "vivo", "iqoo").any(vendor::contains) -> 999
            else -> null
        }
    }

    fun parse(output: String): List<User> {
        val users = mutableListOf<User>()
        output.lineSequence().forEach { line ->
            val info = Regex("UserInfo\\{(\\d+):([^:}]*):[^}]*}").find(line)
            val verbose = Regex("(?:^|\\s)(?:id=|User ID: ?)(\\d+)", RegexOption.IGNORE_CASE).find(line)
            val id = (info?.groupValues?.get(1) ?: verbose?.groupValues?.get(1))?.toIntOrNull()
            val type = Regex("(?:android\\.os\\.usertype\\.)?(?:profile|full|system)\\.[\\w.]+", RegexOption.IGNORE_CASE)
                .find(line)?.value.orEmpty()
            if (id != null) {
                val name = info?.groupValues?.get(2)
                    ?: Regex("name=([^,}]+)").find(line)?.groupValues?.get(1).orEmpty()
                users += User(id, name, type)
            } else if (type.isNotEmpty() && users.isNotEmpty()) {
                users[users.lastIndex] = users.last().copy(type = type)
            }
        }
        return users.distinctBy { it.id }
    }

    fun discover(manufacturer: String, brand: String, users: List<User>, allowGuess: Boolean = true): List<Int> {
        val hint = vendorId(manufacturer, brand)
        fun rank(user: User): Int = when {
            user.type.endsWith("profile.CLONE", ignoreCase = true) -> 0
            listOf("MANAGED", "PRIVATE", "GUEST").any { user.type.endsWith(it, ignoreCase = true) } -> 9
            listOf("clone", "dual", "double", "multiapp", "分身", "双开").any { it in user.name.lowercase() } -> 1
            user.id == hint -> 2
            user.id in setOf(999, 128, 95) -> 3
            else -> 9
        }
        val actual = users.filter { it.id in 1..21474 && rank(it) < 9 }.sortedBy(::rank).map { it.id }.distinct()
        if (actual.isNotEmpty() || users.isNotEmpty() || !allowGuess) return actual
        return listOfNotNull(hint)
    }

    fun accessibilityServices(current: String, component: String): String =
        (current.trim().takeUnless { it == "null" }.orEmpty().split(':').filter(String::isNotBlank) + component)
            .distinct().joinToString(":")

    fun canStart(component: String, userId: Int, allowedPackages: List<String>, cloneIds: List<Int>): Boolean =
        Regex("[\\w.]+/[\\w.$]+").matches(component) &&
            component.substringBefore('/') in allowedPackages && component.substringBefore('/') != "dev.phoneagent.app" &&
            userId > 0 && userId in cloneIds

    fun validUrl(url: String): Boolean = url.length <= 8192 &&
        Regex("[A-Za-z][A-Za-z0-9+.-]*://[^\\s\\p{Cntrl}]+").matches(url)
}
