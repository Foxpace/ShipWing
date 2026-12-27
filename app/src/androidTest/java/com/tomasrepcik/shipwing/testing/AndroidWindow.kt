package com.tomasrepcik.shipwing.testing

import android.view.accessibility.AccessibilityNodeInfo

internal fun AccessibilityNodeInfo.findNode(
    matches: (AccessibilityNodeInfo) -> Boolean,
): AccessibilityNodeInfo? {
    if (matches(this)) return this
    return (0 until childCount).firstNotNullOfOrNull { index -> getChild(index)?.findNode(matches) }
}
