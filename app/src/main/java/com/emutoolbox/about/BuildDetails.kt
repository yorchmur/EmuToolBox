package com.emutoolbox.about

/**
 * The one-line build summary that About's Copy button puts on the clipboard for bug reports, e.g.
 * `EmuToolBox 0.2.4 (26) · abc1234 · release · Android 15 (API 35) · Google Pixel 8a`.
 *
 * The manufacturer is dropped when the model already starts with it, so a "samsung" "Samsung Galaxy S24"
 * reads "Samsung Galaxy S24" rather than repeating the brand.
 */
fun buildDetailsLine(
    versionName: String,
    versionCode: Int,
    commit: String,
    buildType: String,
    androidRelease: String,
    sdkInt: Int,
    manufacturer: String,
    model: String,
): String {
    val device = deviceName(manufacturer, model)
    return "EmuToolBox $versionName ($versionCode) · $commit · $buildType · Android $androidRelease (API $sdkInt) · $device"
}

private fun deviceName(manufacturer: String, model: String): String {
    val brand = manufacturer.trim().replaceFirstChar { it.titlecase() }
    val name = model.trim()
    return when {
        brand.isEmpty() -> name
        name.isEmpty() -> brand
        name.startsWith(brand, ignoreCase = true) -> name
        else -> "$brand $name"
    }
}
