package com.example.data.seed

import com.example.data.local.EtfDailyFlowEntity
import com.example.data.local.EtfMetaEntity
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/**
 * Generates a realistic offline preview dataset matching Section 4 & Section 6.3.4:
 * - 65 curated A-share ETFs (25 Broad + 40 Sector across all 13 industry tracks)
 * - 60 trading days ending 2026-12-01 (weekdays only)
 * - Coherent scale, NAV trajectories, contrarian divergence ("越跌越买" & "越涨越赎"),
 *   continuous streaks, and a split_adjusted marker demonstration.
 */
object DemoDataGenerator {

  private data class EtfSeedSpec(
    val code: String,
    val name: String,
    val market: String,
    val category: String,
    val trackGroup: String,
    val isFlagship: Boolean,
    val baseScaleBillion: Double, // 亿元
    val baseNav: Double,
    val defaultFavorite: Boolean = false,
    val recentBias: RecentBias = RecentBias.NEUTRAL,
  )

  private enum class RecentBias {
    CONTRARIAN_BUY, // 越跌越买：近期净值回落但资金持续大幅净流入
    PROFIT_TAKING, // 越涨越赎：近期净值上涨但资金连续净流出
    STRONG_INFLOW, // 持续放量吸金
    OUTFLOW_WEAK, // 资金流出
    NEUTRAL,
  }

  private val curatedPool = listOf(
    // ===== 宽基 ETF (25只) =====
    EtfSeedSpec("510300", "沪深300ETF华泰柏瑞", "SH", "broad", "沪深300", true, 3620.0, 4.18, defaultFavorite = true, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("510310", "沪深300ETF易方达", "SH", "broad", "沪深300", false, 2380.0, 4.02, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("510330", "沪深300ETF华夏", "SH", "broad", "沪深300", false, 1690.0, 4.12, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("159919", "沪深300ETF嘉实", "SZ", "broad", "沪深300", false, 1480.0, 4.15, recentBias = RecentBias.CONTRARIAN_BUY),

    EtfSeedSpec("512050", "中证A500ETF华夏", "SH", "broad", "中证A500", true, 385.0, 1.06, defaultFavorite = true, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("159338", "中证A500ETF国泰", "SZ", "broad", "中证A500", false, 342.0, 1.05, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("563360", "A500ETF华泰柏瑞", "SH", "broad", "中证A500", false, 290.0, 1.07, recentBias = RecentBias.STRONG_INFLOW),

    EtfSeedSpec("510050", "上证50ETF华夏", "SH", "broad", "上证50", true, 1540.0, 2.74, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("510100", "上证50ETF易方达", "SH", "broad", "上证50", false, 285.0, 1.41, recentBias = RecentBias.NEUTRAL),

    EtfSeedSpec("510500", "中证500ETF南方", "SH", "broad", "中证500", true, 1080.0, 5.96, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("510510", "中证500ETF广发", "SH", "broad", "中证500", false, 210.0, 1.82, recentBias = RecentBias.OUTFLOW_WEAK),
    EtfSeedSpec("159922", "中证500ETF嘉实", "SZ", "broad", "中证500", false, 195.0, 5.88, recentBias = RecentBias.PROFIT_TAKING),

    EtfSeedSpec("512100", "中证1000ETF南方", "SH", "broad", "中证1000", true, 635.0, 2.48, recentBias = RecentBias.OUTFLOW_WEAK),
    EtfSeedSpec("159845", "中证1000ETF华夏", "SZ", "broad", "中证1000", false, 390.0, 2.45, recentBias = RecentBias.OUTFLOW_WEAK),
    EtfSeedSpec("560010", "中证1000ETF广发", "SH", "broad", "中证1000", false, 315.0, 2.44, recentBias = RecentBias.NEUTRAL),

    EtfSeedSpec("159915", "创业板ETF易方达", "SZ", "broad", "创业板指", true, 880.0, 2.25, defaultFavorite = true, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("159949", "创业板50ETF华安", "SZ", "broad", "创业板指", false, 325.0, 1.04, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("159977", "创业板ETF天弘", "SZ", "broad", "创业板指", false, 128.0, 2.21, recentBias = RecentBias.NEUTRAL),

    EtfSeedSpec("588000", "科创50ETF华夏", "SH", "broad", "科创50", true, 965.0, 1.08, defaultFavorite = true, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("588080", "科创板50ETF易方达", "SH", "broad", "科创50", false, 595.0, 1.05, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("588050", "科创50ETF工银", "SH", "broad", "科创50", false, 162.0, 1.06, recentBias = RecentBias.NEUTRAL),

    EtfSeedSpec("588190", "科创100ETF华夏", "SH", "broad", "科创100", true, 122.0, 0.96, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("588800", "科创100ETF易方达", "SH", "broad", "科创100", false, 114.0, 0.95, recentBias = RecentBias.NEUTRAL),

    EtfSeedSpec("563300", "中证2000ETF华泰柏瑞", "SH", "broad", "中证2000", true, 86.0, 1.09, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("159531", "中证2000ETF南方", "SZ", "broad", "中证2000", false, 64.0, 1.08, recentBias = RecentBias.OUTFLOW_WEAK),

    // ===== 行业 / 主题 ETF (40只，覆盖 13 个核心赛道) =====
    // 1. 半导体/芯片
    EtfSeedSpec("512480", "半导体ETF国联安", "SH", "sector", "半导体/芯片", true, 286.0, 1.13, defaultFavorite = true, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("588200", "科创芯片ETF嘉实", "SH", "sector", "半导体/芯片", false, 245.0, 1.48, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("159995", "芯片ETF华夏", "SZ", "sector", "半导体/芯片", false, 268.0, 1.24, recentBias = RecentBias.OUTFLOW_WEAK),

    // 2. 人工智能/通信
    EtfSeedSpec("515880", "通信ETF国泰", "SH", "sector", "人工智能/通信", true, 148.0, 1.42, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("159819", "人工智能ETF易方达", "SZ", "sector", "人工智能/通信", false, 165.0, 0.98, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("515070", "人工智能AIETF华夏", "SH", "sector", "人工智能/通信", false, 92.0, 1.19, recentBias = RecentBias.NEUTRAL),

    // 3. 计算机/信创
    EtfSeedSpec("512720", "计算机ETF国泰", "SH", "sector", "计算机/信创", true, 78.0, 1.08, recentBias = RecentBias.OUTFLOW_WEAK),
    EtfSeedSpec("159998", "计算机ETF天弘", "SZ", "sector", "计算机/信创", false, 68.0, 0.91, recentBias = RecentBias.NEUTRAL),
    EtfSeedSpec("562570", "信创ETF华夏", "SH", "sector", "计算机/信创", false, 45.0, 1.02, recentBias = RecentBias.OUTFLOW_WEAK),

    // 4. 证券
    EtfSeedSpec("512880", "证券ETF国泰", "SH", "sector", "证券", true, 368.0, 1.18, defaultFavorite = true, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("512000", "券商ETF华宝", "SH", "sector", "证券", false, 275.0, 1.09, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("159841", "证券ETF天弘", "SZ", "sector", "证券", false, 118.0, 1.04, recentBias = RecentBias.OUTFLOW_WEAK),

    // 5. 银行
    EtfSeedSpec("512800", "银行ETF华宝", "SH", "sector", "银行", true, 126.0, 1.46, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("515020", "银行ETF华夏", "SH", "sector", "银行", false, 54.0, 1.38, recentBias = RecentBias.NEUTRAL),
    EtfSeedSpec("512700", "银行基金ETF南方", "SH", "sector", "银行", false, 48.0, 1.41, recentBias = RecentBias.NEUTRAL),

    // 6. 红利低波
    EtfSeedSpec("510880", "红利ETF华泰柏瑞", "SH", "sector", "红利低波", true, 215.0, 3.24, defaultFavorite = true, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("512890", "红利低波ETF华泰柏瑞", "SH", "sector", "红利低波", false, 152.0, 1.18, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("515180", "100红利ETF易方达", "SH", "sector", "红利低波", false, 108.0, 1.44, recentBias = RecentBias.STRONG_INFLOW),

    // 7. 医药/创新药
    EtfSeedSpec("512010", "医药ETF易方达", "SH", "sector", "医药/创新药", true, 232.0, 0.41, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("512170", "医疗ETF华宝", "SH", "sector", "医药/创新药", false, 248.0, 0.36, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("159992", "创新药ETF银华", "SZ", "sector", "医药/创新药", false, 128.0, 0.78, recentBias = RecentBias.NEUTRAL),

    // 8. 新能源/光伏/电池
    EtfSeedSpec("515790", "光伏ETF华泰柏瑞", "SH", "sector", "新能源/光伏/电池", true, 134.0, 0.89, recentBias = RecentBias.OUTFLOW_WEAK),
    EtfSeedSpec("516160", "新能源ETF南方", "SH", "sector", "新能源/光伏/电池", false, 118.0, 0.67, recentBias = RecentBias.NEUTRAL),
    EtfSeedSpec("159755", "电池ETF广发", "SZ", "sector", "新能源/光伏/电池", false, 96.0, 0.74, recentBias = RecentBias.STRONG_INFLOW),

    // 9. 军工
    EtfSeedSpec("512660", "军工ETF国泰", "SH", "sector", "军工", true, 146.0, 1.12, recentBias = RecentBias.NEUTRAL),
    EtfSeedSpec("512670", "国防ETF鹏华", "SH", "sector", "军工", false, 84.0, 0.78, recentBias = RecentBias.NEUTRAL),
    EtfSeedSpec("512810", "军工龙头ETF富国", "SH", "sector", "军工", false, 72.0, 0.65, recentBias = RecentBias.OUTFLOW_WEAK),

    // 10. 消费/白酒
    EtfSeedSpec("512690", "酒ETF鹏华", "SH", "sector", "消费/白酒", true, 168.0, 0.64, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("159928", "消费ETF汇添富", "SZ", "sector", "消费/白酒", false, 154.0, 0.86, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("515170", "食品饮料ETF华夏", "SH", "sector", "消费/白酒", false, 76.0, 0.62, recentBias = RecentBias.NEUTRAL),

    // 11. 有色/黄金
    EtfSeedSpec("518880", "黄金ETF华安", "SH", "sector", "有色/黄金", true, 326.0, 6.18, defaultFavorite = true, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("159937", "黄金ETF博时", "SZ", "sector", "有色/黄金", false, 168.0, 6.14, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("512400", "有色金属ETF南方", "SH", "sector", "有色/黄金", false, 88.0, 1.16, recentBias = RecentBias.NEUTRAL),

    // 12. 传媒/游戏
    EtfSeedSpec("159869", "游戏ETF华夏", "SZ", "sector", "传媒/游戏", true, 102.0, 1.07, recentBias = RecentBias.PROFIT_TAKING),
    EtfSeedSpec("512980", "传媒ETF广发", "SH", "sector", "传媒/游戏", false, 68.0, 0.84, recentBias = RecentBias.OUTFLOW_WEAK),
    EtfSeedSpec("516010", "游戏ETF国泰", "SH", "sector", "传媒/游戏", false, 44.0, 1.05, recentBias = RecentBias.NEUTRAL),

    // 13. 港股科技
    EtfSeedSpec("513180", "恒生科技指数ETF华夏", "SH", "sector", "港股科技", true, 354.0, 0.68, defaultFavorite = true, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("513130", "恒生科技ETF华泰柏瑞", "SH", "sector", "港股科技", false, 312.0, 0.66, recentBias = RecentBias.CONTRARIAN_BUY),
    EtfSeedSpec("513330", "恒生互联网ETF华夏", "SH", "sector", "港股科技", false, 298.0, 0.45, recentBias = RecentBias.STRONG_INFLOW),
    EtfSeedSpec("513050", "中概互联网ETF易方达", "SH", "sector", "港股科技", false, 342.0, 1.28, recentBias = RecentBias.NEUTRAL),
  )

  fun generate(
    existingFavorites: Set<String> = emptySet(),
  ): Pair<List<EtfMetaEntity>, List<EtfDailyFlowEntity>> {
    val tradingDates = generateTradingDates(count = 60, endYear = 2026, endMonth = 12, endDay = 1)
    val metaEntities = curatedPool.map { spec ->
      EtfMetaEntity(
        code = spec.code,
        name = spec.name,
        market = spec.market,
        category = spec.category,
        trackGroup = spec.trackGroup,
        isFlagship = spec.isFlagship,
        isFavorite = if (existingFavorites.isEmpty()) spec.defaultFavorite else (spec.code in existingFavorites),
      )
    }

    val flowEntities = ArrayList<EtfDailyFlowEntity>(curatedPool.size * tradingDates.size)
    val rng = Random(20261201)

    // Shared market regime factor across the 60 days for realistic co-movement
    val marketFactor = DoubleArray(tradingDates.size) { idx ->
      val wave = kotlin.math.sin(idx * 0.24) * 0.9
      val noise = (rng.nextDouble() - 0.49) * 1.6
      wave + noise
    }

    for ((etfIdx, spec) in curatedPool.withIndex()) {
      var nav = spec.baseNav * (0.94 + rng.nextDouble() * 0.12)
      var shares = (spec.baseScaleBillion * 10000.0) / nav // 万份

      val etfRng = Random(spec.code.hashCode() * 31 + etfIdx)

      for (dayIdx in tradingDates.indices) {
        val date = tradingDates[dayIdx]
        val daysFromEnd = tradingDates.lastIndex - dayIdx

        // Daily NAV pct change (%)
        var pctChange = marketFactor[dayIdx] * (if (spec.category == "broad") 0.65 else 0.95) +
          (etfRng.nextDouble() - 0.5) * (if (spec.category == "broad") 1.4 else 2.6)

        // Daily share change as ratio of total shares
        var shareFlowRatio = (etfRng.nextDouble() - 0.49) * 0.016

        // Shape the last 8 trading days so divergence & streak signals are crisp and realistic
        if (daysFromEnd <= 7) {
          when (spec.recentBias) {
            RecentBias.CONTRARIAN_BUY -> {
              pctChange = -0.35 - etfRng.nextDouble() * 1.05
              shareFlowRatio = 0.0045 + etfRng.nextDouble() * 0.0085
            }
            RecentBias.PROFIT_TAKING -> {
              pctChange = 0.55 + etfRng.nextDouble() * 1.45
              shareFlowRatio = -(0.0055 + etfRng.nextDouble() * 0.0095)
            }
            RecentBias.STRONG_INFLOW -> {
              pctChange = 0.15 + (etfRng.nextDouble() - 0.35) * 1.3
              shareFlowRatio = 0.004 + etfRng.nextDouble() * 0.009
            }
            RecentBias.OUTFLOW_WEAK -> {
              pctChange = -0.25 + (etfRng.nextDouble() - 0.6) * 1.2
              shareFlowRatio = -(0.004 + etfRng.nextDouble() * 0.008)
            }
            RecentBias.NEUTRAL -> {
              if (daysFromEnd == 0) {
                shareFlowRatio = (etfRng.nextDouble() - 0.48) * 0.012
              }
            }
          }
        }

        pctChange = pctChange.coerceIn(-6.8, 7.2)
        nav = (nav * (1.0 + pctChange / 100.0)).coerceAtLeast(0.25)

        val shareChange = shares * shareFlowRatio // 万份
        shares = (shares + shareChange).coerceAtLeast(5000.0)

        val netInflowWan = shareChange * nav // 万份 * 元/份 = 万元
        val totalScaleYi = (shares * nav) / 10000.0 // 亿元

        // Demonstrate one split-adjusted historical record on 588000 (18 days ago)
        val isSplitDemo = (spec.code == "588000" && daysFromEnd == 18)
        // Latest date uses exact NAV (false), with 3 late-reporting HK/QDII ETFs marked as estimated on day 0
        val isEstimated = (daysFromEnd == 0 && spec.trackGroup == "港股科技" && !spec.isFlagship)

        flowEntities.add(
          EtfDailyFlowEntity(
            tradeDate = date,
            code = spec.code,
            shares = round2(shares),
            shareChange = round2(shareChange),
            nav = round4(nav),
            pctChange = round2(pctChange),
            netInflowAmount = round2(netInflowWan),
            totalScale = round2(totalScaleYi),
            isEstimated = isEstimated,
            splitAdjusted = isSplitDemo,
          ),
        )
      }
    }

    return metaEntities to flowEntities
  }

  private fun generateTradingDates(count: Int, endYear: Int, endMonth: Int, endDay: Int): List<String> {
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, endYear)
      set(Calendar.MONTH, endMonth - 1)
      set(Calendar.DAY_OF_MONTH, endDay)
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
    }
    val result = ArrayList<String>(count)
    while (result.size < count) {
      val dow = cal.get(Calendar.DAY_OF_WEEK)
      if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        result.add(String.format(Locale.US, "%04d-%02d-%02d", y, m, d))
      }
      cal.add(Calendar.DAY_OF_MONTH, -1)
    }
    return result.reversed()
  }

  private fun round2(v: Double): Double = kotlin.math.round(v * 100.0) / 100.0
  private fun round4(v: Double): Double = kotlin.math.round(v * 10000.0) / 10000.0
}
