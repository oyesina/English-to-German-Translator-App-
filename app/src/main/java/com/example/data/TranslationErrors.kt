package com.example.data

import android.util.Log
import com.example.BuildConfig

/** An error whose message was written by us and is safe to show on screen. */
class UserFacingException(message: String) : Exception(message)

/**
 * Logs a failure without leaking what the user said. Library exceptions can quote the request or
 * response in their message, so release builds only record the exception type.
 */
internal fun logFailure(tag: String, what: String, e: Throwable) {
    if (BuildConfig.DEBUG) {
        Log.w(tag, what, e)
    } else {
        Log.w(tag, "$what (${e.javaClass.simpleName})")
    }
}
