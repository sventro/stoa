/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2022-2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.androidutils.ui

import android.os.Build
import android.os.Bundle
import android.os.ResultReceiver
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import androidx.core.content.getSystemService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun View.hideKeyboard() {
    val imm = context?.getSystemService<InputMethodManager>()
    imm?.hideSoftInputFromWindow(windowToken, 0)
}

suspend fun View.hideKeyboardAndAwaitAnimation() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !rootWindowInsets.isVisible(WindowInsets.Type.ime())) {
        // Keyboard is already hidden, no need to do anything
        return
    }

    val imm = context?.getSystemService<InputMethodManager>() ?: return
    val future = CompletableDeferred<Unit>()

    val requested = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        setOnApplyWindowInsetsListener { view, insets ->
            if (!insets.isVisible(WindowInsets.Type.ime())) {
                future.complete(Unit)
                // Remove the listener now, it's a single use operation
                setOnApplyWindowInsetsListener(null)
            }
            insets
        }
        imm.hideSoftInputFromWindow(windowToken, 0)
    } else {
        @Suppress("DEPRECATION")
        imm.hideSoftInputFromWindow(windowToken, 0, object : ResultReceiver(null) {
            override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
                if (resultCode == InputMethodManager.RESULT_UNCHANGED_HIDDEN || resultCode == InputMethodManager.RESULT_HIDDEN) {
                    future.complete(Unit)
                }
            }
        })
    }

    if (requested) {
        // Await the future to ensure the keyboard hide animation has completed before proceeding
        withTimeoutOrNull(1.seconds) { future.await() }
    }
}

fun View.showKeyboard(andRequestFocus: Boolean = false) {
    if (andRequestFocus) {
        requestFocus()
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowInsetsController?.show(WindowInsets.Type.ime())
    } else {
        val imm = context?.getSystemService<InputMethodManager>()
        @Suppress("DEPRECATION")
        imm?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT)
    }
}

fun View.isKeyboardVisible(): Boolean {
    val imm = context?.getSystemService<InputMethodManager>()
    return imm?.isAcceptingText == true
}

// FORK (Stoa): bounded. An unbounded wait parked SoftKeyboardEffect forever whenever a window-focus
// event never arrived, leaving the composer focused with no IME attached — and the effect only
// re-armed on a composerMode / showTextFormatting change, so the state stuck. On timeout the caller
// proceeds to request focus and show the keyboard anyway instead of suspending silently.
suspend fun View.awaitWindowFocus(timeout: Duration = 1.seconds) = withTimeoutOrNull(timeout) {
    suspendCancellableCoroutine { continuation ->
        if (hasWindowFocus()) {
            continuation.resume(Unit)
        } else {
            val listener = object : ViewTreeObserver.OnWindowFocusChangeListener {
                override fun onWindowFocusChanged(hasFocus: Boolean) {
                    if (hasFocus) {
                        viewTreeObserver.removeOnWindowFocusChangeListener(this)
                        continuation.resume(Unit)
                    }
                }
            }

            viewTreeObserver.addOnWindowFocusChangeListener(listener)

            continuation.invokeOnCancellation {
                viewTreeObserver.removeOnWindowFocusChangeListener(listener)
            }
        }
    }
}
