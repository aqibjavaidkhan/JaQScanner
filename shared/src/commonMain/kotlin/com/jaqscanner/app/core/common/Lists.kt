package com.jaqscanner.app.core.common

/** Takes [item] out and puts it where [onto] was. */
fun <T> List<T>.moved(item: T, onto: T): List<T> = toMutableList().apply { add(this@moved.indexOf(onto), removeAt(indexOf(item))) }
