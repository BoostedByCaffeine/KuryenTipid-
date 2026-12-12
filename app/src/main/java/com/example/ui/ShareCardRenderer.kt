package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BillSplitMode
import com.example.data.DiscountType
import com.example.data.MeterCheckMode
import java.io.File
import java.io.FileOutputStream

object ShareCardRenderer {

    fun buildPlainTextSummary(state: KuryenTipidUiState): String {
        val summary = state.billSummary
        val sb = StringBuilder()
        sb.appendLine("KURYENTIPID — BILL BREAKDOWN")
        sb.appendLine("Utility: ${state.utilityName} (${Formatters.rate(summary.effectiveRatePerKwh)})")
        if (summary.meralcoTierStepDelta > 0.0) {
            sb.appendLine("Includes MERALCO tier step (+${Formatters.peso(summary.meralcoTierStepDelta)}/kWh)")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("Estimated Monthly Bill: ${Formatters.pesoRounded(summary.roundedMonthlyCost)}")
        sb.appendLine(
            "Realistic Range (±12%): ~${Formatters.pesoRounded(summary.estimateLowCost)} – ${Formatters.pesoRounded(summary.estimateHighCost)}"
        )
        sb.appendLine("Daily Cost: ${Formatters.peso(summary.totalDailyCost)}/day")
        sb.appendLine("Monthly Usage: ${Formatters.kwh(summary.totalMonthlyKwh)}")
        if (summary.standbyMonthlyKwh > 0.0) {
            sb.appendLine("Includes Standby Load: +${Formatters.kwh(summary.standbyMonthlyKwh)}")
        }
        if (summary.discountEligible && summary.discountAmount > 0.0) {
            val label = when (state.discountType) {
                DiscountType.SENIOR_CITIZEN -> "Senior Citizen Discount (5%)"
                DiscountType.LIFELINE_4PS -> "ERC Lifeline Discount (${(summary.discountPercent * 100).toInt()}%)"
                DiscountType.NONE -> "Discount"
            }
            sb.appendLine("$label: -${Formatters.peso(summary.discountAmount)}")
        }
        sb.appendLine()

        val activeBreakdowns = summary.breakdowns.filter { it.item.isEnabled }
        if (activeBreakdowns.isNotEmpty()) {
            sb.appendLine("ACTIVE APPLIANCES")
            activeBreakdowns
                .sortedByDescending { it.monthlyCost }
                .forEach { entry ->
                    val qty = if (entry.item.quantity > 1) " x${entry.item.quantity}" else ""
                    val avgHours = entry.item.resolvedUsagePattern().effectiveDailyAverage()
                    sb.appendLine(
                        "• ${entry.item.name}$qty (${Formatters.watts(entry.item.watts)}, " +
                            "${Formatters.hours(avgHours)}/day): " +
                            "${Formatters.pesoCompact(entry.monthlyCost)}/mo (${Formatters.percent(entry.shareFraction)})"
                    )
                }
            sb.appendLine()
        }

        sb.appendLine("BILL SPLIT")
        if (state.splitMode == BillSplitMode.EVEN) {
            sb.appendLine(
                "Even Split (${state.splitSummary.evenMemberCount} people): " +
                    "${Formatters.peso(state.splitSummary.evenPerPersonMonthly)}/person"
            )
        } else {
            sb.appendLine("Shared + Personal Split:")
            state.splitSummary.memberBreakdowns.forEach { memberShare ->
                sb.appendLine(
                    "• ${memberShare.member.name}: ${Formatters.peso(memberShare.totalMonthly)} " +
                        "(Shared ${Formatters.pesoCompact(memberShare.sharedPortionMonthly)} + " +
                        "Personal ${Formatters.pesoCompact(memberShare.personalMonthly)})"
                )
            }
        }

        if (state.meterReading.mode == MeterCheckMode.CUMULATIVE_DIAL) {
            state.meterComparison?.let { meter ->
                sb.appendLine()
                sb.appendLine("METER CROSS-CHECK (${meter.billingDays} days)")
                sb.appendLine(
                    "Actual: ${Formatters.kwh(meter.actualKwh)} (${Formatters.peso(meter.actualBill)})"
                )
                sb.appendLine(
                    "Variance vs. List: ${Formatters.signedKwh(meter.varianceKwh)} (${Formatters.signedPeso(meter.variancePesos)})"
                )
            }
        } else {
            state.monthlyComparison?.let { monthly ->
                sb.appendLine()
                sb.appendLine("MONTHLY kWh COMPARISON")
                sb.appendLine(
                    "Last Month: ${Formatters.kwh(monthly.lastMonthKwh)} • This Month: ${Formatters.kwh(monthly.thisMonthKwh)}"
                )
                sb.appendLine(
                    "Change: ${Formatters.signedKwh(monthly.deltaKwh)} (${Formatters.signedPercent(monthly.percentChange)}, ${Formatters.signedPeso(monthly.deltaPesos)})"
                )
            }
        }

        return sb.toString().trim()
    }

    fun renderAndSaveCardUri(context: Context, state: KuryenTipidUiState): Uri? {
        return runCatching {
            val bitmap = renderReceiptBitmap(context, state)
            val cacheFolder = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val imageFile = File(cacheFolder, "kuryentipid_bill_summary.png")
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
        }.getOrNull()
    }

    fun shareCardImage(context: Context, state: KuryenTipidUiState): Boolean {
        val uri = renderAndSaveCardUri(context, state) ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, buildPlainTextSummary(state))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            intent,
            context.getString(R.string.share_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return true
    }

    fun sharePlainText(context: Context, state: KuryenTipidUiState) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "KuryenTipid Bill Breakdown")
            putExtra(Intent.EXTRA_TEXT, buildPlainTextSummary(state))
        }
        val chooser = Intent.createChooser(
            intent,
            context.getString(R.string.share_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun renderReceiptBitmap(context: Context, state: KuryenTipidUiState): Bitmap {
        val summary = state.billSummary
        val width = 1080
        val pad = 72f
        val contentWidth = width - pad * 2f

        val topItems = summary.breakdowns
            .filter { it.item.isEnabled }
            .sortedByDescending { it.monthlyCost }
            .take(8)
        val splitLines = if (state.splitMode == BillSplitMode.EVEN) 1 else state.splitSummary.memberBreakdowns.size
        val hasAdjustments = summary.standbyMonthlyKwh > 0.0 || (summary.discountEligible && summary.discountAmount > 0.0)
        val adjustmentExtra = if (hasAdjustments) 54 else 0
        val hasMeter = (state.meterReading.mode == MeterCheckMode.CUMULATIVE_DIAL && state.meterComparison != null) ||
            (state.meterReading.mode == MeterCheckMode.MONTHLY_COMPARISON && state.monthlyComparison != null)
        val meterExtra = if (hasMeter) 190 else 0

        val height = (690 + adjustmentExtra + topItems.size * 92 + splitLines * 76 + meterExtra).coerceAtLeast(960)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val baseTypeface = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val bgColor = Color.parseColor("#FAFAFA")
        val cardColor = Color.parseColor("#FFFFFF")
        val borderColor = Color.parseColor("#E5E5E5")
        val primaryInk = Color.parseColor("#0A0A0A")
        val secondaryInk = Color.parseColor("#525252")

        canvas.drawColor(bgColor)

        val cardRect = RectF(36f, 36f, width - 36f, height - 36f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(cardRect, 28f, 28f, borderPaint)

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2.5f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInk
            typeface = boldTypeface
            textSize = 42f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryInk
            typeface = baseTypeface
            textSize = 26f
            letterSpacing = 0.08f
        }
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInk
            typeface = boldTypeface
            textSize = 96f
            fontFeatureSettings = "tnum"
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryInk
            typeface = boldTypeface
            textSize = 32f
            fontFeatureSettings = "tnum"
        }
        val bodySecondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryInk
            typeface = baseTypeface
            textSize = 26f
            fontFeatureSettings = "tnum"
        }
        val rightBoldPaint = Paint(bodyBoldPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightSecondaryPaint = Paint(bodySecondaryPaint).apply { textAlign = Paint.Align.RIGHT }

        var y = 112f

        // Brand emblem (Lightning-Percentage badge)
        val badgeSize = 56f
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryInk }
        canvas.drawRoundRect(RectF(pad, y - 42f, pad + badgeSize, y + 14f), 14f, 14f, badgePaint)
        val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FAFAFA") }
        canvas.drawCircle(pad + 17f, y - 25f, 5.5f, markPaint)
        canvas.drawCircle(pad + 39f, y - 3f, 5.5f, markPaint)
        val boltPath = Path().apply {
            moveTo(pad + 36f, y - 32f)
            lineTo(pad + 20f, y - 13f)
            lineTo(pad + 28f, y - 13f)
            lineTo(pad + 20f, y + 4f)
            lineTo(pad + 36f, y - 15f)
            lineTo(pad + 28f, y - 15f)
            close()
        }
        canvas.drawPath(boltPath, markPaint)

        canvas.drawText("KuryenTipid", pad + 74f, y, titlePaint)
        canvas.drawText(
            "${state.utilityName} • ${Formatters.rate(summary.effectiveRatePerKwh)}",
            width - pad,
            y - 4f,
            rightSecondaryPaint
        )

        y += 46f
        canvas.drawLine(pad, y, width - pad, y, linePaint)

        // Hero Monthly Bill
        y += 58f
        canvas.drawText("ESTIMATED MONTHLY BILL", pad, y, labelPaint)
        y += 108f
        canvas.drawText(Formatters.pesoRounded(summary.roundedMonthlyCost), pad, y, heroPaint)

        y += 42f
        canvas.drawText(
            "~${Formatters.pesoRounded(summary.estimateLowCost)} – ${Formatters.pesoRounded(summary.estimateHighCost)} est. (±12%)",
            pad,
            y,
            bodySecondaryPaint
        )

        y += 50f
        canvas.drawText(
            "Daily: ${Formatters.peso(summary.totalDailyCost)}/day",
            pad,
            y,
            bodyBoldPaint
        )
        canvas.drawText(
            "Monthly Usage: ${Formatters.kwh(summary.totalMonthlyKwh)}",
            width - pad,
            y,
            rightBoldPaint
        )

        if (hasAdjustments) {
            y += 38f
            val notes = buildList {
                if (summary.standbyMonthlyKwh > 0.0) add("Standby +${Formatters.kwh(summary.standbyMonthlyKwh)}")
                if (summary.discountEligible && summary.discountAmount > 0.0) {
                    add("Discount -${Formatters.peso(summary.discountAmount)}")
                }
            }.joinToString(" • ")
            canvas.drawText(notes, pad, y, bodySecondaryPaint)
        }

        y += 42f
        canvas.drawLine(pad, y, width - pad, y, linePaint)

        // Top Appliances
        y += 54f
        canvas.drawText("APPLIANCE BREAKDOWN", pad, y, labelPaint)
        y += 24f

        val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryInk }

        topItems.forEach { entry ->
            y += 44f
            val qtySuffix = if (entry.item.quantity > 1) " ×${entry.item.quantity}" else ""
            canvas.drawText("${entry.item.name}$qtySuffix", pad, y, bodyBoldPaint)
            canvas.drawText(
                "${Formatters.pesoCompact(entry.monthlyCost)}/mo",
                width - pad,
                y,
                rightBoldPaint
            )

            y += 30f
            val avgHours = entry.item.resolvedUsagePattern().effectiveDailyAverage()
            val subText = "${Formatters.watts(entry.item.watts)} • ${Formatters.hours(avgHours)}/day • ${Formatters.percent(entry.shareFraction)}"
            canvas.drawText(subText, pad, y, bodySecondaryPaint)

            val barY = y + 12f
            canvas.drawRoundRect(RectF(pad, barY, pad + contentWidth, barY + 8f), 4f, 4f, barTrackPaint)
            val fillWidth = (contentWidth * entry.shareFraction).coerceAtLeast(8f)
            canvas.drawRoundRect(RectF(pad, barY, pad + fillWidth, barY + 8f), 4f, 4f, barFillPaint)
            y += 18f
        }

        y += 34f
        canvas.drawLine(pad, y, width - pad, y, linePaint)

        // Bill Split Summary
        y += 54f
        val splitHeader = if (state.splitMode == BillSplitMode.EVEN) {
            "EVEN BILL SPLIT (${state.splitSummary.evenMemberCount} PEOPLE)"
        } else {
            "SHARED + PERSONAL SPLIT"
        }
        canvas.drawText(splitHeader, pad, y, labelPaint)

        if (state.splitMode == BillSplitMode.EVEN) {
            y += 52f
            canvas.drawText("Per Person Monthly", pad, y, bodyBoldPaint)
            canvas.drawText(
                Formatters.peso(state.splitSummary.evenPerPersonMonthly),
                width - pad,
                y,
                rightBoldPaint
            )
        } else {
            state.splitSummary.memberBreakdowns.forEach { memberShare ->
                y += 50f
                canvas.drawText(memberShare.member.name, pad, y, bodyBoldPaint)
                canvas.drawText(
                    Formatters.peso(memberShare.totalMonthly),
                    width - pad,
                    y,
                    rightBoldPaint
                )
                y += 24f
                canvas.drawText(
                    "Shared ${Formatters.pesoCompact(memberShare.sharedPortionMonthly)} + Personal ${Formatters.pesoCompact(memberShare.personalMonthly)}",
                    pad,
                    y,
                    bodySecondaryPaint
                )
            }
        }

        if (state.meterReading.mode == MeterCheckMode.CUMULATIVE_DIAL) {
            state.meterComparison?.let { meter ->
                y += 40f
                canvas.drawLine(pad, y, width - pad, y, linePaint)
                y += 52f
                canvas.drawText("METER CROSS-CHECK (${meter.billingDays} DAYS)", pad, y, labelPaint)
                y += 48f
                canvas.drawText("Actual Meter Bill", pad, y, bodyBoldPaint)
                canvas.drawText(
                    "${Formatters.peso(meter.actualBill)} (${Formatters.kwh(meter.actualKwh)})",
                    width - pad,
                    y,
                    rightBoldPaint
                )
                y += 32f
                canvas.drawText(
                    "Variance vs. List: ${Formatters.signedKwh(meter.varianceKwh)} (${Formatters.signedPeso(meter.variancePesos)})",
                    pad,
                    y,
                    bodySecondaryPaint
                )
            }
        } else {
            state.monthlyComparison?.let { monthly ->
                y += 40f
                canvas.drawLine(pad, y, width - pad, y, linePaint)
                y += 52f
                canvas.drawText("MONTHLY kWh COMPARISON", pad, y, labelPaint)
                y += 48f
                canvas.drawText("This Month vs. Last Month", pad, y, bodyBoldPaint)
                canvas.drawText(
                    "${Formatters.signedKwh(monthly.deltaKwh)} (${Formatters.signedPercent(monthly.percentChange)})",
                    width - pad,
                    y,
                    rightBoldPaint
                )
                y += 32f
                canvas.drawText(
                    "Last: ${Formatters.kwh(monthly.lastMonthKwh)} • This: ${Formatters.kwh(monthly.thisMonthKwh)} • ${Formatters.signedPeso(monthly.deltaPesos)}",
                    pad,
                    y,
                    bodySecondaryPaint
                )
            }
        }

        return bitmap
    }
}
