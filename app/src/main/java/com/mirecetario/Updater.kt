package com.mirecetario

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST_RELEASE = "https://api.github.com/repos/damagr/MiRecetario/releases/latest"

data class Update(val version: String, val apkUrl: String)

fun isNewer(candidate: String, current: String): Boolean {
    fun parts(version: String) = version.split(".").map { it.toIntOrNull() ?: 0 }
    return parts(candidate).zip(parts(current)).firstOrNull { (a, b) -> a != b }?.let { (a, b) -> a > b } ?: false
}

/** Devuelve la última release si es más nueva que la app instalada. */
fun findUpdate(): Update? {
    val release = JSONObject(open(LATEST_RELEASE).inputStream.bufferedReader().use { it.readText() })
    val version = release.getString("tag_name").removePrefix("v")
    if (!isNewer(version, BuildConfig.VERSION_NAME)) return null
    val assets = release.getJSONArray("assets")
    return (0 until assets.length()).map { assets.getJSONObject(it).getString("browser_download_url") }
        .firstOrNull { it.endsWith(".apk") }
        ?.let { Update(version, it) }
}

fun downloadApk(context: Context, update: Update): File {
    val file = File(context.cacheDir, "updates/MiRecetario.apk")
    file.parentFile!!.mkdirs()
    open(update.apkUrl).inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
    return file
}

/** Abre el instalador de Android, que comprueba que la firma sea la misma y pide confirmación. */
fun installApk(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 20_000
    readTimeout = 20_000
    setRequestProperty("User-Agent", "MiRecetario")
}
