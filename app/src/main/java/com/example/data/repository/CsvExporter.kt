package com.example.data.repository

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

  /**
   * Exports locally cached ETF daily capital flow history to a UTF-8 BOM CSV file
   * inside cacheDir/exports and returns a FileProvider ShareSheet Intent.
   * Zero storage permissions required.
   */
  fun exportAndBuildShareIntent(
    context: Context,
    metaByCode: Map<String, EtfMetaEntity>,
    flows: List<EtfDailyFlowEntity>,
  ): Result<Intent> = runCatching {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val file = File(exportDir, "etf_capital_flow_$stamp.csv")

    val sb = StringBuilder()
    // UTF-8 BOM for clean Chinese display in Excel / WPS / Numbers
    sb.append('\uFEFF')
    sb.appendLine(
      "交易日期,ETF代码,ETF名称,市场,大类,跟踪赛道,总份额(万份),份额变动(万份),单位净值,日涨跌幅(%),净流入金额(万元),最新规模(亿元),收盘估算,折算还原",
    )

    for (flow in flows) {
      val meta = metaByCode[flow.code]
      val categoryCn = if (meta?.category == "broad") "宽基" else "行业"
      sb.append(escapeCsv(flow.tradeDate)).append(',')
      sb.append(escapeCsv(flow.code)).append(',')
      sb.append(escapeCsv(meta?.name ?: flow.code)).append(',')
      sb.append(escapeCsv(meta?.market ?: "")).append(',')
      sb.append(escapeCsv(categoryCn)).append(',')
      sb.append(escapeCsv(meta?.trackGroup ?: "")).append(',')
      sb.append(String.format(Locale.US, "%.2f", flow.shares)).append(',')
      sb.append(String.format(Locale.US, "%.2f", flow.shareChange)).append(',')
      sb.append(String.format(Locale.US, "%.4f", flow.nav)).append(',')
      sb.append(String.format(Locale.US, "%.2f", flow.pctChange)).append(',')
      sb.append(String.format(Locale.US, "%.2f", flow.netInflowAmount)).append(',')
      sb.append(String.format(Locale.US, "%.2f", flow.totalScale)).append(',')
      sb.append(if (flow.isEstimated) "是" else "否").append(',')
      sb.appendLine(if (flow.splitAdjusted) "是" else "否")
    }

    file.writeText(sb.toString(), Charsets.UTF_8)

    val uri = FileProvider.getUriForFile(
      context,
      "${context.packageName}.fileprovider",
      file,
    )

    Intent(Intent.ACTION_SEND).apply {
      type = "text/csv"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, "A股 ETF 每日资金流向历史数据 ($stamp)")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }

  private fun escapeCsv(raw: String): String {
    val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n')
    return if (needsQuotes) "\"${raw.replace("\"", "\"\"")}\"" else raw
  }
}
