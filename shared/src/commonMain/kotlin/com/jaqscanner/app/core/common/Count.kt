package com.jaqscanner.app.core.common

internal fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"
