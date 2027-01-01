package com.jaqscanner.app.core.ui

import androidx.navigation.NavType
import androidx.savedstate.SavedState
import androidx.savedstate.read
import androidx.savedstate.write
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/** Navigation finds the type of an enum argument by itself on Android only. */
inline fun <reified T : Enum<T>> enumArgument(): Pair<KType, NavType<*>> = typeOf<T>() to object : NavType<T>(isNullableAllowed = false) {
    override fun put(bundle: SavedState, key: String, value: T) = bundle.write { putString(key, value.name) }

    override fun get(bundle: SavedState, key: String): T? = bundle.read { getStringOrNull(key) }?.let { enumValueOf<T>(it) }

    override fun parseValue(value: String): T = enumValueOf(value)

    override fun serializeAsValue(value: T): String = value.name
}
