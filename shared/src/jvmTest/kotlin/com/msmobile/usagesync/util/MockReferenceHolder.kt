package com.msmobile.usagesync.util

/** Hands a mock created inside a `createViewModel()` factory back to the test for verification. */
class MockReferenceHolder<T> {
    var value: T? = null
}
