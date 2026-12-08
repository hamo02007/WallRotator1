package com.m7md.wallrotator.core.time

fun interface TimeSource {
    fun nowMillis(): Long
}
