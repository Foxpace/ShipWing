package com.tomasrepcik.shipwing.core.common

import android.content.res.Resources
import androidx.annotation.StringRes

sealed interface UiText {
    data class Resource(
        @param:StringRes val id: Int,
        val formatArgs: List<Any> = emptyList(),
    ) : UiText
}

fun createUiText(@StringRes id: Int, vararg formatArgs: Any): UiText = UiText.Resource(id, formatArgs.toList())

@Suppress("SpreadOperator")
fun UiText.resolve(resources: Resources): String = when (this) {
    is UiText.Resource -> resources.getString(id, *formatArgs.toTypedArray())
}
