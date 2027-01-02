package com.msmobile.usagesync.drive

import okhttp3.HttpUrl

/** The OAuth client of type "Desktop app". Google doesn't treat [secret] as confidential for this type. */
data class OAuthClient(val id: String, val secret: String, val authUrl: HttpUrl, val tokenUrl: HttpUrl)
