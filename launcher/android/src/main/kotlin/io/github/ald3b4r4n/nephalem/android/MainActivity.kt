package io.github.ald3b4r4n.nephalem.android

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.DisplayMetrics
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import io.github.ald3b4r4n.nephalem.core.GameSettings
import io.github.ald3b4r4n.nephalem.core.ReleaseAsset
import io.github.ald3b4r4n.nephalem.core.ReleaseInfo
import io.github.ald3b4r4n.nephalem.core.tr
import io.github.ald3b4r4n.nephalem.ui.AppState
import io.github.ald3b4r4n.nephalem.ui.NephalemApp
import io.github.ald3b4r4n.nephalem.ui.Platform
import io.github.ald3b4r4n.nephalem.ui.Screen
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.diasurgical.devilutionx.BuildConfig
import org.diasurgical.devilutionx.DevilutionXSDLActivity
import org.diasurgical.devilutionx.ExternalFilesManager

class MainActivity : ComponentActivity() {
    private var pendingFiles: CompletableDeferred<List<Uri>>? = null
    private var appState: AppState? = null

    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        pendingFiles?.complete(uris)
    }

    /** Mesma pasta que o motor usa (getExternalFilesDir), para dados, saves e diablo.ini. */
    private val gameDir: File by lazy { File(ExternalFilesManager(this).externalFilesDirectory).apply { mkdirs() } }

    private val platform = object : Platform {
        override val appVersion: String = BuildConfig.VERSION_NAME
        override val isDesktop = false
        override val dataDir: File get() = gameDir
        override val configDir: File get() = gameDir

        override fun screenSize(): Pair<Int, Int> {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            // O jogo roda sempre em paisagem.
            return maxOf(metrics.widthPixels, metrics.heightPixels) to minOf(metrics.widthPixels, metrics.heightPixels)
        }

        override fun imageResource(name: String): ImageBitmap? = runCatching {
            assets.open(name).use { BitmapFactory.decodeStream(it).asImageBitmap() }
        }.getOrNull()

        override suspend fun importGameData(onProgress: (Float?) -> Unit): String? {
            val deferred = CompletableDeferred<List<Uri>>()
            pendingFiles = deferred
            filePicker.launch(arrayOf("*/*"))
            val uris = deferred.await()
            if (uris.isEmpty()) return null
            return withContext(Dispatchers.IO) { copyMpqs(uris, onProgress) }
        }

        override fun launchGame(settings: GameSettings): Result<Unit> = runCatching {
            val intent = Intent(this@MainActivity, DevilutionXSDLActivity::class.java)
                .putExtra(DevilutionXSDLActivity.EXTRA_ARGS, arrayOf(settings.edition.arg, "--lang", settings.language.gameCode))
            startActivity(intent)
        }

        override fun openFolder(dir: File) {
            appState?.message(tr("Os arquivos do jogo ficam em", "Game files are in", "Los archivos del juego están en") + " ${dir.absolutePath}")
        }

        override val updateDir: File get() = File(cacheDir, "updates").apply { mkdirs() }

        override fun pickUpdateAsset(release: ReleaseInfo): ReleaseAsset? = release.asset { it.endsWith(".apk") }

        override fun verifyUpdate(file: File) = verifyApk(file)

        override fun canInstallUpdates(): Boolean = packageManager.canRequestPackageInstalls()

        override fun requestInstallPermission() {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            }
        }

        override fun installUpdate(file: File) {
            val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.files", file)
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this) {
            val state = appState
            if (state != null && state.current.value != Screen.HOME) {
                state.go(Screen.HOME)
            } else {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        }

        setContent {
            val scope = rememberCoroutineScope()
            val state = remember { AppState(platform, scope).also { appState = it } }
            NephalemApp(state)
        }
    }

    override fun onResume() {
        super.onResume()
        // Ao voltar do jogo, relê dados e configurações.
        appState?.refreshData()
    }

    private fun displayName(uri: Uri): String? =
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun sizeOf(uri: Uri): Long =
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
        } ?: 0L

    private fun copyMpqs(uris: List<Uri>, onProgress: (Float?) -> Unit): String {
        val picked = uris.mapNotNull { uri -> displayName(uri)?.let { uri to it } }
            .filter { (_, name) -> name.endsWith(".mpq", ignoreCase = true) }
        if (picked.isEmpty()) throw IOException(tr("Selecione arquivos .MPQ (ex.: DIABDAT.MPQ)", "Select .MPQ files (e.g. DIABDAT.MPQ)", "Selecciona archivos .MPQ (p. ej. DIABDAT.MPQ)"))
        val total = picked.sumOf { sizeOf(it.first) }.coerceAtLeast(1)
        var done = 0L
        for ((uri, name) in picked) {
            val lower = name.lowercase()
            val target = File(gameDir, if (lower == "diabdat.mpq") "DIABDAT.MPQ" else lower)
            val tmp = File(gameDir, "$lower.part")
            contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output ->
                    val buffer = ByteArray(1 shl 20)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        onProgress((done.toFloat() / total).coerceAtMost(1f))
                    }
                }
            } ?: throw IOException(tr("Não foi possível ler", "Could not read", "No se pudo leer") + " $name")
            target.delete()
            if (!tmp.renameTo(target)) throw IOException(tr("Falha ao gravar", "Failed to write", "Error al escribir") + " $name")
        }
        return tr("Importado", "Imported", "Importado") + ": ${picked.joinToString { it.second }}"
    }

    private fun verifyApk(apk: File) {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0
        val archive = packageManager.getPackageArchiveInfo(apk.path, flags)
            ?: run { apk.delete(); throw IOException(tr("O arquivo baixado não é um APK válido", "The downloaded file is not a valid APK", "El archivo descargado no es un APK válido")) }
        if (archive.packageName != packageName) {
            apk.delete()
            throw IOException(tr("O APK é de outro aplicativo", "The APK belongs to another app", "El APK es de otra aplicación"))
        }
        val a = signatures(archive)
        val b = signatures(packageManager.getPackageInfo(packageName, flags))
        if (a.isNotEmpty() && b.isNotEmpty() && a != b) {
            apk.delete()
            throw IOException(tr("Assinatura diferente da instalada: atualização recusada", "Signature differs from the installed app: update refused", "Firma distinta de la instalada: actualización rechazada"))
        }
    }

    private fun signatures(info: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT < 28) return emptySet()
        val signing = info.signingInfo ?: return emptySet()
        val sigs = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        return sigs.orEmpty().map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
