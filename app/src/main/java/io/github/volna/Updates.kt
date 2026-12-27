package io.github.volna

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Updates from GitHub releases. Asks twice a day at most, or when the shortcut on the app icon is used.
 * An APK is installed only if its hash is the one GitHub gives, and its package and signature are the same as ours.
 */
object Updates {
    private const val REPO = "Vladislav290/volna"
    private const val PAUSE = 12 * 60 * 60 * 1000L
    private const val ACTION_CHECK = "io.github.volna.CHECK_UPDATES"

    private class Release(val version: String, val notes: String, val url: String, val size: Long, val sha256: String)

    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val busy = AtomicBoolean()
    private var screen = WeakReference<Activity>(null)

    private fun prefs(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private fun say(ru: String, en: String) = if (Locale.getDefault().language in setOf("ru", "uk", "be", "kk")) ru else en

    /** Call it from onCreate and onNewIntent of the main activity. */
    fun start(activity: Activity, intent: Intent? = activity.intent) {
        screen = WeakReference(activity)
        val asked = intent?.action == ACTION_CHECK
        if (asked) intent?.action = Intent.ACTION_MAIN
        shortcut(activity)
        val last = prefs(activity).getLong("checked", 0)
        if (asked || System.currentTimeMillis() - last !in 0 until PAUSE) check(activity.applicationContext, asked)
    }

    /**
     * A value that only the owner's own build has. It is remembered, so that an update from GitHub, which is
     * built without it, does not lose it.
     */
    fun kept(context: Context, key: String, built: String): String {
        val prefs = context.getSharedPreferences("kept", Context.MODE_PRIVATE)
        if (built.isEmpty()) return prefs.getString(key, "").orEmpty()
        if (prefs.getString(key, null) != built) prefs.edit().putString(key, built).apply()
        return built
    }

    private fun shortcut(activity: Activity) = runCatching {
        val icon = activity.applicationInfo.icon
        val info = ShortcutInfo.Builder(activity, "updates")
            .setShortLabel(say("Обновления", "Updates"))
            .setLongLabel(say("Проверить обновления", "Check for updates"))
            .setIntent(Intent(ACTION_CHECK).setClass(activity, activity.javaClass))
            .apply { if (icon != 0) setIcon(Icon.createWithResource(activity, icon)) }
            .build()
        activity.getSystemService(ShortcutManager::class.java)?.addDynamicShortcuts(listOf(info))
    }

    private fun toast(ru: String, en: String) = main.post {
        screen.get()?.let { Toast.makeText(it, say(ru, en), Toast.LENGTH_LONG).show() }
    }

    private fun check(context: Context, asked: Boolean) {
        if (!busy.compareAndSet(false, true)) return
        Thread({
            try {
                val release = latest()
                prefs(context).edit().putLong("checked", System.currentTimeMillis()).apply()
                val own = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
                when {
                    release == null || !newer(release.version, own) ->
                        if (asked) toast("Стоит последняя версия, $own", "You have the latest version, $own")
                    asked || prefs(context).getString("skipped", null) != release.version -> main.post { offer(release) }
                }
            } catch (e: Exception) {
                Log.w("Updates", "check failed", e)
                if (asked) toast("Не вышло проверить обновления, посмотри на интернет", "Could not check for updates, is there a connection?")
            } finally {
                busy.set(false)
            }
        }, "updates").start()
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "app-updates")
    }

    private fun latest(): Release? {
        val connection = open("https://api.github.com/repos/$REPO/releases/latest")
        val answer = try {
            when (val code = connection.responseCode) {
                200 -> connection.inputStream.bufferedReader().use { it.readText() }
                404 -> return null // No releases yet.
                else -> throw IOException("HTTP $code")
            }
        } finally {
            connection.disconnect()
        }
        val json = JSONObject(answer)
        val files = json.getJSONArray("assets")
        val apk = (0 until files.length()).map(files::getJSONObject).firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
        return Release(
            json.getString("tag_name").removePrefix("v"),
            json.optString("body").trim(),
            apk.getString("browser_download_url"),
            apk.getLong("size"),
            apk.optString("digest").removePrefix("sha256:"),
        )
    }

    internal fun newer(theirs: String, own: String): Boolean {
        fun parts(version: String) = version.split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(theirs)
        val b = parts(own)
        for (i in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (difference != 0) return difference > 0
        }
        return false
    }

    private fun offer(release: Release) {
        val activity = screen.get()?.takeUnless { it.isFinishing || it.isDestroyed } ?: return
        AlertDialog.Builder(activity)
            .setTitle(say("Вышла версия ${release.version}", "Version ${release.version} is out"))
            .setMessage(release.notes.replace(Regex("[*#`]"), "").trim().take(1500).ifEmpty { say("Обновить сейчас?", "Update now?") })
            .setPositiveButton(say("Обновить", "Update")) { _, _ -> download(activity.applicationContext, release) }
            .setNegativeButton(say("Потом", "Later"), null)
            .setNeutralButton(say("Пропустить", "Skip")) { _, _ -> prefs(activity).edit().putString("skipped", release.version).apply() }
            .show()
    }

    private fun download(context: Context, release: Release) {
        if (!busy.compareAndSet(false, true)) return
        toast("Качаю обновление", "Downloading the update")
        Thread({
            val file = File(context.cacheDir, "update.apk")
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val connection = open(release.url)
                try {
                    if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
                    connection.inputStream.use { from ->
                        file.outputStream().use { to ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = from.read(buffer)
                                if (count < 0) break
                                digest.update(buffer, 0, count)
                                to.write(buffer, 0, count)
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                if (file.length() != release.size || !hash.equals(release.sha256, ignoreCase = true)) throw IOException("damaged file")
                if (!ours(context, file)) throw SecurityException("another signature")
                install(context, file)
            } catch (e: Exception) {
                Log.w("Updates", "update failed", e)
                if (e is SecurityException) {
                    toast("Файл подписан не нашим ключом, не ставлю", "The file has another signature, not installed")
                } else {
                    toast("Обновление не скачалось, попробуй ещё раз", "The update was not downloaded, try again")
                }
            } finally {
                file.delete()
                busy.set(false)
            }
        }, "updates").start()
    }

    private fun ours(context: Context, file: File): Boolean {
        val manager = context.packageManager
        val flag = PackageManager.GET_SIGNING_CERTIFICATES
        val theirs = manager.getPackageArchiveInfo(file.path, flag) ?: return false
        val own = manager.getPackageInfo(context.packageName, flag)
        val a = theirs.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        return theirs.packageName == own.packageName && a.isNotEmpty() && a == own.signingInfo?.apkContentsSigners?.toSet()
    }

    private fun install(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setSize(file.length())
        if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update", 0, file.length()).use { to ->
                file.inputStream().use { it.copyTo(to) }
                session.fsync(to)
            }
            val answer = Intent(context, UpdateReceiver::class.java).setPackage(context.packageName)
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            session.commit(PendingIntent.getBroadcast(context, id, answer, PendingIntent.FLAG_UPDATE_CURRENT or mutable).intentSender)
        }
    }

    internal fun answered(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                val activity = screen.get()?.takeUnless { it.isFinishing || it.isDestroyed }
                if (activity != null) activity.startActivity(ask) else context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS, PackageInstaller.STATUS_FAILURE_ABORTED -> Unit
            else -> {
                Log.w("Updates", "status $status: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
                toast("Система не поставила обновление", "The system did not install the update")
            }
        }
    }
}

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Updates.answered(context, intent)
}
