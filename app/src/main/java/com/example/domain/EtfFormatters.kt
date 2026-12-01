package com.example.domain

import java.util.Locale
import kotlin.math.abs

object EtfFormatters {

  /**
   * Auto-formats net inflow amount given in 万元 (10,000 CNY) into 亿元 or 万元
   * with explicit +/- sign.
   */
  fun formatFlowAmount(amountWan: Double, showSign: Boolean = true): String {
    val absVal = abs(amountWan)
    val sign = when {
      !showSign -> ""
      amountWan > 0.005 -> "+"
      amountWan < -0.005 -> "-"
      else -> ""
    }
    return when {
      absVal >= 10000.0 -> {
        val yi = absVal / 10000.0
        String.format(Locale.US, "%s%.2f亿", sign, yi)
      }
      absVal >= 1000.0 -> {
        String.format(Locale.US, "%s%,.0f万", sign, absVal)
      }
      else -> {
        String.format(Locale.US, "%s%.1f万", sign, absVal)
      }
    }
  }

  /** Compact axis label for charts (e.g., +12.5亿, -3800万) */
  fun formatAxisFlow(amountWan: Double): String {
    val absVal = abs(amountWan)
    val sign = if (amountWan > 0.005) "+" else if (amountWan < -0.005) "-" else ""
    return when {
      absVal >= 10000.0 -> String.format(Locale.US, "%s%.1f亿", sign, absVal / 10000.0)
      absVal >= 100.0 -> String.format(Locale.US, "%s%.0f万", sign, absVal)
      else -> "0"
    }
  }

  fun formatScaleYi(scaleYi: Double): String =
    if (scaleYi >= 1000.0) {
      String.format(Locale.US, "%,.1f亿", scaleYi)
    } else {
      String.format(Locale.US, "%.2f亿", scaleYi)
    }

  fun formatPct(pct: Double): String {
    val sign = if (pct > 0.0001) "+" else ""
    return String.format(Locale.US, "%s%.2f%%", sign, pct)
  }

  fun formatNav(nav: Double): String = String.format(Locale.US, "%.4f", nav)

  fun formatShareChange(shareChangeWan: Double): String {
    val absVal = abs(shareChangeWan)
    val sign = if (shareChangeWan > 0.005) "+" else if (shareChangeWan < -0.005) "-" else ""
    return if (absVal >= 10000.0) {
      String.format(Locale.US, "%s%.2f亿份", sign, absVal / 10000.0)
    } else {
      String.format(Locale.US, "%s%.0f万份", sign, absVal)
    }
  }

  fun formatStreak(streakDays: Int): String = when {
    streakDays > 0 -> "连流入 ${streakDays}日"
    streakDays < 0 -> "连流出 ${abs(streakDays)}日"
    else -> "当日持平"
  }

  fun shortDate(tradeDate: String): String =
    if (tradeDate.length >= 10) tradeDate.substring(5) else tradeDate
}
