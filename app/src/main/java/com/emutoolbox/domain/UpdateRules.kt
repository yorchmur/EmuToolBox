package com.emutoolbox.domain

/** Tags are compared as exact text; never having downloaded counts as an update once a release is known. */
fun isUpdateAvailable(latestTag: String?, previousTag: String?): Boolean =
    latestTag != null && latestTag != previousTag
