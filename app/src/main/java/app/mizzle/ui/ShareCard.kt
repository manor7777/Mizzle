package app.mizzle.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import app.mizzle.data.Copy
import app.mizzle.data.Line
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Everything on the shared picture. */
class ShareInfo(
    val line: Line, val glyph: Glyph, val place: String, val details: String,
    val bg: Color, val fg: Color, val muted: Color, val accent: Color,
)

/** The headline and weather as a square picture. */
fun shareBitmap(i: ShareInfo): Bitmap {
    val size = 1080
    val pad = 84f
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(i.bg.toArgb())
    c.drawBitmap(glyphBitmap(i.glyph, i.fg, Color.Transparent, 170), pad - 24, pad - 24, null)

    fun paint(px: Float, color: Color, face: Typeface) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = px; this.color = color.toArgb(); typeface = face
    }
    fun layout(text: CharSequence, p: TextPaint) =
        StaticLayout.Builder.obtain(text, 0, text.length, p, (size - 2 * pad).toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

    // *accent* marks become coloured spans.
    val head = SpannableString(Copy.plain(i.line.headline))
    var at = 0
    i.line.headline.split("*").forEachIndexed { n, part ->
        if (n % 2 == 1 && part.isNotEmpty()) head.setSpan(ForegroundColorSpan(i.accent.toArgb()), at, at + part.length, 0)
        at += part.length
    }
    val sub = layout(i.line.sub, paint(42f, i.muted, Typeface.SANS_SERIF))
    // Shrink the headline until it and the small print fit between the icon and the footer.
    var px = 132f
    var title: StaticLayout
    do {
        title = layout(head, paint(px, i.fg, Typeface.create("sans-serif-black", Typeface.NORMAL)))
        px -= 6f
    } while (px > 48f && title.height + 36 + sub.height > 600)
    var y = 270f
    c.save(); c.translate(pad, y); title.draw(c); c.restore()
    y += title.height + 36
    c.save(); c.translate(pad, y); sub.draw(c); c.restore()

    val place = layout(i.place, paint(44f, i.fg, Typeface.DEFAULT_BOLD).also { it.isFakeBoldText = false })
    c.save(); c.translate(pad, size - pad - 116); place.draw(c); c.restore()
    c.drawText(i.details, pad, size - pad, paint(36f, i.muted, Typeface.SANS_SERIF))
    val brand = paint(30f, i.muted, Typeface.create("sans-serif-light", Typeface.NORMAL)).apply { letterSpacing = 0.35f; textAlign = Paint.Align.RIGHT }
    c.drawText("MIZZLE", size - pad + 10, pad + 60, brand)
    return bmp
}

suspend fun shareWeather(ctx: Context, info: ShareInfo) {
    val file = withContext(Dispatchers.Default) {
        val dir = File(ctx.cacheDir, "share").also { it.mkdirs() }
        File(dir, "mizzle.png").also { f -> f.outputStream().use { shareBitmap(info).compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.share", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
}
