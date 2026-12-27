package com.tomasrepcik.shipwing.accounts.google

val GOOGLE_PLAY_SCOPE_URIS = listOf(
    "https://www.googleapis.com/auth/androidpublisher",
    "https://www.googleapis.com/auth/playdeveloperreporting",
)

val GOOGLE_AUTHORIZATION_SCOPE_URIS = GOOGLE_PLAY_SCOPE_URIS + listOf(
    "email",
    "profile",
    "openid",
)
