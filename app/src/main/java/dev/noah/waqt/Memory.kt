package dev.noah.waqt

/**
* What it keeps, on the device: the things he told it and the things it noticed,
* in one list, newest first. Search is plain word overlap so it works with no
* network and no model; the model is an upgrade, not a requirement.
*/
object Memory {
data class Item(val text: String, val at: Long, val kind: String)

fun add(list: List<Item>, item: Item, keep: Int = 200): List<Item> {
val without = list.filterNot { it.text == item.text && it.kind == item.kind }
return (listOf(item) + without).take(keep)
}

fun search(list: List<Item>, query: String, limit: Int = 5): List<Item> {
val words = query.split(Regex("\\s+")).map { it.trim() }.filter { it.length > 2 }
if (words.isEmpty()) return emptyList()
return list.map { it to words.count { w -> it.text.contains(w, ignoreCase = true) } }
.filter { it.second > 0 }
.sortedByDescending { it.second }
.take(limit)
.map { it.first }
}
}
