package com.jchuang1977.numbertrail.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * Safely unwraps any ContextWrapper layers (including our LocalizedContextWrapper)
 * to retrieve the hosting Activity required by AdMob full-screen ads and UMP forms.
 */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
