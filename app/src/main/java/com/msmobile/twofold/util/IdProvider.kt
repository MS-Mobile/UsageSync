package com.msmobile.twofold.util

import java.util.UUID

/** Injected instead of `UUID.randomUUID()` so tests can predict IDs. */
class IdProvider {
    fun generateId(): UUID = UUID.randomUUID()
}
