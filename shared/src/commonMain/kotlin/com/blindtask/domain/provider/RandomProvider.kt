package com.blindtask.domain.provider

interface RandomProvider {
    fun <T> pickFrom(list: List<T>): T
}

class DefaultRandomProvider : RandomProvider {
    override fun <T> pickFrom(list: List<T>): T = list.random()
}

class FixedIndexRandomProvider(private val index: Int = 0) : RandomProvider {
    override fun <T> pickFrom(list: List<T>): T = list[index.coerceIn(0, list.lastIndex)]
}
