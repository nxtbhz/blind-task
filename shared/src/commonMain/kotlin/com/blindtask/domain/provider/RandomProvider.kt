package com.blindtask.domain.provider

interface RandomProvider {
    fun <T> pickFrom(list: List<T>): T
    fun nextInt(bound: Int): Int
}

class DefaultRandomProvider : RandomProvider {
    override fun <T> pickFrom(list: List<T>): T = list.random()
    override fun nextInt(bound: Int): Int = kotlin.random.Random.nextInt(bound)
}

class FixedIndexRandomProvider(private val index: Int = 0) : RandomProvider {
    override fun <T> pickFrom(list: List<T>): T = list[index.coerceIn(0, list.lastIndex)]
    override fun nextInt(bound: Int): Int = index.coerceIn(0, bound - 1)
}
