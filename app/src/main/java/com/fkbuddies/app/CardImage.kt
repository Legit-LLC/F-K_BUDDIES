package com.fkbuddies.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.json.JSONObject

/** Draws the card (never the typed words), saves it to Pictures/FKBuddies and opens Share. */
fun saveCardImage(context: Context, card: JSONObject) {
    fun tell(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    if (Build.VERSION.SDK_INT < 29) { tell("Saving card images needs Android 10 or newer"); return }
    runCatching {
        val v = card.vectors()
        val tier = rarity(v)
        val color = tierColors[tiers.indexOf(tier)].toArgb()

        val art = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(art.asImageBitmap()), Size(600f, 600f)) { drawCreature(v) }

        val image = Bitmap.createBitmap(1080, 1500, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(image)
        canvas.drawColor(0xFF15151F.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 28f
        paint.color = color
        canvas.drawRect(20f, 20f, 1060f, 1480f, paint)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 72f
        canvas.drawText(speciesName(v, card.getInt("n")), 540f, 140f, paint)
        paint.textSize = 44f
        canvas.drawText(tier.uppercase(), 540f, 210f, paint)
        canvas.drawBitmap(art, 240f, 240f, null)
        paint.color = -1
        paint.textSize = 32f
        canvas.drawText(listOf("VOL", "MAS", "MUT", "COL", "AGG", "ANO").zip(v) { n, x -> "$n ${x.toInt()}" }.joinToString("  "), 540f, 900f, paint)
        canvas.drawText("Tube #${card.getInt("n")} • Hatched ${card.optString("date", "unknown")}", 540f, 1430f, paint)
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        text.color = -1
        text.textSize = 40f
        val report = labReport(v)
        canvas.translate(80f, 960f)
        StaticLayout.Builder.obtain(report, 0, report.length, text, 920).setAlignment(Layout.Alignment.ALIGN_CENTER).build().draw(canvas)

        val values = ContentValues()
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "fkbuddies-${card.getInt("n")}.png")
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FKBuddies")
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        tell("Saved to Pictures/FKBuddies")
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share card"))
    }.onFailure { tell("Could not save the card") }
}
