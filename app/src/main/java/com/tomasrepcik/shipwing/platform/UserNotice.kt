package com.tomasrepcik.shipwing.platform

// The snapshot belongs to this notice, never to whichever error happened most recently.
data class UserNotice(
    val message: UiText,
    val issue: DiagnosticIssue? = null,
)

fun AppError.toUserNotice(message: UiText = toUserMessage()) = UserNotice(message, toDiagnosticIssue())
