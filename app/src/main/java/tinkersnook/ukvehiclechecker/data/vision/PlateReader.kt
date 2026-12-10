package tinkersnook.ukvehiclechecker.data.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import tinkersnook.ukvehiclechecker.domain.PlateCandidate
import tinkersnook.ukvehiclechecker.domain.PlateParser
import tinkersnook.ukvehiclechecker.domain.RegistrationNormaliser
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface ReadOutcome {
    data class Found(val candidates: List<PlateCandidate>) : ReadOutcome
    data object NothingFound : ReadOutcome
    data object Unreadable : ReadOutcome

    /** The text recognition data file is not in the app. See HANDOFF.md. */
    data object NotSetUp : ReadOutcome
}

/** What the screens show after a read: the text to put in the search box (if any) and a message. */
data class ScanOutcome(val text: String?, val message: String) {
    companion object {
        fun from(outcome: ReadOutcome): ScanOutcome = when (outcome) {
            is ReadOutcome.Found -> {
                val best = outcome.candidates.first()
                val shown = RegistrationNormaliser.format(best.text)
                ScanOutcome(
                    shown,
                    if (best.score >= 3) {
                        "Read $shown${if (best.corrected) " (some characters corrected)" else ""}. Check it against the plate, then press Search."
                    } else {
                        "Read $shown, but it may not be a registration. Check it before searching."
                    },
                )
            }
            ReadOutcome.NothingFound -> ScanOutcome(null, "No registration found. Try a closer, straighter picture of the plate.")
            ReadOutcome.Unreadable -> ScanOutcome(null, "That picture could not be read.")
            ReadOutcome.NotSetUp -> ScanOutcome(null, "Reading pictures is not set up: the text recognition data file is missing from this build.")
        }
    }
}

/**
 * Reads text from a picture with Tesseract, an open-source reader that runs entirely on the phone and sends nothing
 * anywhere, then picks registrations out of it. The picture is read once and not kept. Accuracy on real photos is
 * untested; Tesseract is usually weaker than cloud readers on angled, dirty or glary plates.
 */
object PlateReader {
    private const val DATA_NAME = "eng.traineddata"
    private const val MAX_SIDE = 1600
    private const val WHITELIST = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val lock = Mutex()

    suspend fun read(context: Context, uri: Uri): ReadOutcome = withContext(Dispatchers.Default) {
        val bitmap = decode(context, uri) ?: return@withContext ReadOutcome.Unreadable
        read(context, bitmap)
    }

    suspend fun read(context: Context, source: Bitmap): ReadOutcome = withContext(Dispatchers.Default) {
        lock.withLock { readLocked(context, source) }
    }

    private fun readLocked(context: Context, source: Bitmap): ReadOutcome {
        val dataRoot = prepareData(context) ?: return ReadOutcome.NotSetUp
        val bitmap = scaled(source)
        val api = TessBaseAPI()
        try {
            if (!api.init(dataRoot.absolutePath, "eng")) return ReadOutcome.Unreadable
            api.setVariable("tessedit_char_whitelist", WHITELIST)
            val lines = mutableListOf<String>()
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT)
            api.setImage(bitmap)
            lines += api.getUTF8Text().orEmpty().lines()
            val first = PlateParser.candidates(lines).firstOrNull()
            if (first == null || first.score < 4) {
                // Second pass on a grey, higher-contrast copy.
                api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
                api.setImage(contrast(bitmap))
                lines += api.getUTF8Text().orEmpty().lines()
            }
            val candidates = PlateParser.candidates(lines)
            return if (candidates.isEmpty()) ReadOutcome.NothingFound else ReadOutcome.Found(candidates)
        } catch (_: Exception) {
            return ReadOutcome.Unreadable
        } finally {
            api.recycle()
        }
    }

    /** Tesseract needs the data file as a real file, so it is copied out of the app's assets once per app version. */
    private fun prepareData(context: Context): File? {
        val tessdata = File(context.filesDir, "tessdata")
        val target = File(tessdata, DATA_NAME)
        val stamp = File(tessdata, "stamp")
        val version = runCatching {
            PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0)).toString()
        }.getOrDefault("0")
        if (target.exists() && target.length() > 0 && stamp.exists() && stamp.readText() == version) return context.filesDir
        return try {
            tessdata.mkdirs()
            context.assets.open("tessdata/$DATA_NAME").use { input -> target.outputStream().use { input.copyTo(it) } }
            stamp.writeText(version)
            context.filesDir
        } catch (_: IOException) {
            if (target.exists() && target.length() > 0) context.filesDir else null
        }
    }

    private fun decode(context: Context, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > MAX_SIDE) {
                    val f = MAX_SIDE.toDouble() / longest
                    decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
    } catch (_: Exception) {
        null
    }

    private fun scaled(source: Bitmap): Bitmap {
        val soft = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
        val longest = maxOf(soft.width, soft.height)
        if (longest <= MAX_SIDE) return soft
        val f = MAX_SIDE.toFloat() / longest
        return Bitmap.createScaledBitmap(soft, (soft.width * f).toInt().coerceAtLeast(1), (soft.height * f).toInt().coerceAtLeast(1), true)
    }

    private fun contrast(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val matrix = ColorMatrix().apply {
            setSaturation(0f)
            postConcat(ColorMatrix(floatArrayOf(1.8f, 0f, 0f, 0f, -120f, 0f, 1.8f, 0f, 0f, -120f, 0f, 0f, 1.8f, 0f, -120f, 0f, 0f, 0f, 1f, 0f)))
        }
        Canvas(out).drawBitmap(source, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) })
        return out
    }
}
