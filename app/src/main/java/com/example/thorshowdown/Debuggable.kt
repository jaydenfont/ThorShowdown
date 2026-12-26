package com.example.thorshowdown

import android.content.Context
import android.content.pm.ApplicationInfo

/** Whether this is a debug build, which may expose more to a connected computer. */
internal fun Context.isDebuggable(): Boolean = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
