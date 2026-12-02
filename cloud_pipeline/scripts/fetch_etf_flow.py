#!/usr/bin/env python3
"""
A股 ETF 每日真实申赎资金流向采集与静态 JSON 生成脚本
==================================================
严格对齐 Android 客户端静态 JSON 接口规范：
  - docs/meta.json
  - docs/summary/recent_60d.json
  - docs/daily/YYYY-MM-DD.json

核心策略：
1. A 股交易日历校验（非交易日直接退出，零无效提交）
2. 双保险数据源：
   - 份额主数据源：上交所公开 ETF 规模接口 (query.sse.com.cn) + 深交所公开基金份额接口 (www.szse.cn)
   - 单位净值与行情：AKShare (fund_etf_fund_info_em / fund_etf_hist_em / fund_etf_spot_em)
   - 降级策略：当日单位净值未披露时以收盘价计算并标记 is_estimated: true，次日 09:00 自动覆盖精确值
3. 份额折算防护（±30% 份额跳变 + 净值反比例核验，自动还原可比份额并标记 split_adjusted: true）
4. 缺失保护：单只标的抓取失败时不写入虚假 0 值，避免污染次日差值
"""

from __future__ import annotations

import argparse
import json
import logging
import math
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import akshare as ak
import pandas as pd
import requests

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
)
logger = logging.getLogger("etf_flow")

BJ_TZ = timezone(timedelta(hours=8))
ROOT_DIR = Path(__file__).resolve().parent.parent
POOL_PATH = ROOT_DIR / "etf_pool.json"
DOCS_DIR = ROOT_DIR / "docs"
DAILY_DIR = DOCS_DIR / "daily"
SUMMARY_DIR = DOCS_DIR / "summary"

HTTP_SESSION = requests.Session()
HTTP_SESSION.headers.update(
    {
        "User-Agent": (
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            "AppleWebKit/537.36 (KHTML, like Gecko) "
            "Chrome/128.0.0.0 Safari/537.36"
        )
    }
)


def now_bj() -> datetime:
    return datetime.now(BJ_TZ)


def load_etf_pool() -> List[Dict[str, Any]]:
    with POOL_PATH.open("r", encoding="utf-8") as f:
        pool = json.load(f)
    logger.info("Loaded %d ETFs from %s", len(pool), POOL_PATH.name)
    return pool


def get_trading_dates_list() -> List[str]:
    """Fetch A-share trading calendar from Sina via AKShare (YYYY-MM-DD ascending)."""
    try:
        df = ak.tool_trade_date_hist_sina()
        dates = [str(d)[:10] for d in df["trade_date"].tolist()]
        dates.sort()
        return dates
    except Exception as exc:
        logger.warning("Failed to fetch A-share trade calendar via akshare: %s", exc)
        # Fallback: weekdays within recent 180 days
        today = now_bj().date()
        fallback = []
        for i in range(180, -1, -1):
            d = today - timedelta(days=i)
            if d.weekday() < 5:
                fallback.append(d.strftime("%Y-%m-%d"))
        return fallback


def resolve_target_dates(
    calendar: List[str],
    explicit_date: Optional[str],
    backfill_days: int,
    force: bool,
) -> List[str]:
    today_bj = now_bj()
    today_str = today_bj.strftime("%Y-%m-%d")

    if explicit_date:
        if explicit_date not in calendar and not force:
            logger.info("%s is not an A-share trading day. Exiting cleanly.", explicit_date)
            return []
        return [explicit_date]

    if backfill_days > 0:
        valid = [d for d in calendar if d <= today_str]
        if today_bj.hour < 16 and valid and valid[-1] == today_str:
            valid = valid[:-1]
        return valid[-backfill_days:]

    # Scheduled run logic:
    # - Morning run (00:00~14:59 BJT): refresh previous trading day with finalized shares/NAV
    # - Evening run (15:00~23:59 BJT): fetch today if today is a trading day
    if today_bj.hour < 15:
        prev_days = [d for d in calendar if d < today_str]
        if not prev_days:
            return []
        target = prev_days[-1]
        logger.info("Morning reconciliation run -> targeting previous trading day %s", target)
        return [target]

    if today_str not in calendar and not force:
        logger.info("Today (%s) is not an A-share trading day. Zero commits.", today_str)
        return []
    return [today_str]


def fetch_sse_shares(trade_date: str) -> Dict[str, float]:
    """
    Fetch Shanghai Stock Exchange (SH) official ETF total shares for trade_date.
    Returns dict: {code -> shares_in_wan (万份)}
    """
    shares_map: Dict[str, float] = {}
    url = "https://query.sse.com.cn/commonQuery.do"
    headers = {
        "Referer": "https://www.sse.com.cn/assortment/fund/etf/scale/",
        "Host": "query.sse.com.cn",
    }

    page = 1
    while page <= 25:
        params = {
            "isPagination": "true",
            "pageHelp.pageSize": "100",
            "pageHelp.pageNo": str(page),
            "pageHelp.beginPage": str(page),
            "pageHelp.cacheSize": "1",
            "pageHelp.endPage": str(page),
            "sqlId": "COMMON_SSE_ZQPZ_ETFZL_XXPL_ETFGM_SEARCH_L",
            "STAT_DATE": trade_date,
        }
        try:
            resp = HTTP_SESSION.get(url, params=params, headers=headers, timeout=15)
            resp.raise_for_status()
            payload = resp.json()
            rows = payload.get("pageHelp", {}).get("data", []) or payload.get("result", [])
            if not rows:
                break
            for row in rows:
                code = str(row.get("SEC_CODE", "")).strip()
                raw_val = row.get("TOT_VOL")
                if code and raw_val not in (None, "", "-"):
                    try:
                        # SSE TOT_VOL is in 万份
                        val = float(str(raw_val).replace(",", ""))
                        if val > 0:
                            shares_map[code] = val
                    except ValueError:
                        continue
            page_count = int(payload.get("pageHelp", {}).get("pageCount", 1) or 1)
            if page >= page_count:
                break
            page += 1
            time.sleep(0.15)
        except Exception as exc:
            logger.warning("SSE share query failed on page %d (%s): %s", page, trade_date, exc)
            break

    logger.info("SSE official shares fetched for %s: %d ETFs", trade_date, len(shares_map))
    return shares_map


def fetch_szse_shares(trade_date: str) -> Dict[str, float]:
    """
    Fetch Shenzhen Stock Exchange (SZ) official ETF total shares.
    SZSE public report API returns latest published shares (for current/recent day).
    Returns dict: {code -> shares_in_wan (万份)}
    """
    shares_map: Dict[str, float] = {}
    url = "https://www.szse.cn/api/report/ShowReport/data"
    headers = {"Referer": "https://www.szse.cn/market/product/list/etfList/index.html"}

    page = 1
    while page <= 30:
        params = {
            "SHOWTYPE": "JSON",
            "CATALOGID": "1945",
            "TABKEY": "tab1",
            "PAGENO": str(page),
            "txtQueryDate": trade_date,
            "random": str(time.time()),
        }
        try:
            resp = HTTP_SESSION.get(url, params=params, headers=headers, timeout=15)
            resp.raise_for_status()
            data_list = resp.json()
            if not data_list or not isinstance(data_list, list):
                break
            tab = data_list[0]
            rows = tab.get("data", [])
            if not rows:
                break
            for row in rows:
                raw_code = str(row.get("sys_key", "") or row.get("jjdm", "")).strip()
                # Strip any HTML anchor wrapper if SZSE wraps code in <a>
                if ">" in raw_code and "<" in raw_code:
                    raw_code = raw_code.split(">")[1].split("<")[0].strip()
                # SZSE column dqgm (当前规模/份额) is in 份 or 万份 depending on field
                raw_share = row.get("dqgm") or row.get("fe") or ""
                if raw_code and raw_share not in ("", "-"):
                    try:
                        val = float(str(raw_share).replace(",", ""))
                        # SZSE dqgm is reported in 份 when > 1e7, convert to 万份
                        shares_wan = val / 10000.0 if val > 5_000_000 else val
                        if shares_wan > 0:
                            shares_map[raw_code] = shares_wan
                    except ValueError:
                        continue
            meta = tab.get("metadata", {})
            page_count = int(meta.get("pagecount", 1) or 1)
            if page >= page_count:
                break
            page += 1
            time.sleep(0.15)
        except Exception as exc:
            logger.warning("SZSE share query failed on page %d (%s): %s", page, trade_date, exc)
            break

    logger.info("SZSE official shares fetched for %s: %d ETFs", trade_date, len(shares_map))
    return shares_map


def fetch_spot_snapshot() -> Dict[str, Dict[str, float]]:
    """
    Fetch Eastmoney real-time / latest closing ETF snapshot via AKShare as fallback for
    close price, pct_change, and latest circulating shares/scale.
    """
    spot_map: Dict[str, Dict[str, float]] = {}
    try:
        df = ak.fund_etf_spot_em()
        for _, row in df.iterrows():
            code = str(row.get("代码", "")).strip()
            if not code:
                continue
            close_price = _safe_float(row.get("最新价")) or _safe_float(row.get("昨收"))
            pct_change = _safe_float(row.get("涨跌幅"))
            raw_shares = _safe_float(row.get("最新份额")) or _safe_float(row.get("流通份额"))
            if raw_shares and raw_shares > 0:
                shares_wan = (raw_shares / 10000.0) if raw_shares > 5_000_000 else raw_shares
            else:
                # Fallback: derive shares (万份) from market cap (元) / price
                mkt_cap = _safe_float(row.get("总市值")) or _safe_float(row.get("流通市值"))
                if mkt_cap and mkt_cap > 0 and close_price and close_price > 0:
                    shares_wan = (mkt_cap / close_price) / 10000.0
                else:
                    shares_wan = 0.0
            spot_map[code] = {
                "close": close_price or 0.0,
                "pct_change": pct_change or 0.0,
                "shares_wan": shares_wan or 0.0,
            }
        logger.info("AKShare ETF spot snapshot loaded: %d ETFs", len(spot_map))
    except Exception as exc:
        logger.warning("AKShare fund_etf_spot_em failed: %s", exc)
    return spot_map


def fetch_nav_and_price_for_etf(
    code: str,
    trade_date: str,
    spot_info: Optional[Dict[str, float]],
) -> Tuple[Optional[float], Optional[float], bool]:
    """
    Returns (nav_or_close, pct_change, is_estimated).
    Priority:
      1. Official NAV from ak.fund_etf_fund_info_em (is_estimated=False)
      2. Daily close price from ak.fund_etf_hist_em (is_estimated=True)
      3. Spot snapshot close price if trade_date == today (is_estimated=True)
    """
    compact_date = trade_date.replace("-", "")

    # 1. Official unit NAV
    try:
        nav_df = ak.fund_etf_fund_info_em(
            fund=code,
            start_date=compact_date,
            end_date=compact_date,
        )
        if nav_df is not None and not nav_df.empty:
            row = nav_df.iloc[-1]
            nav_val = _safe_float(row.get("单位净值"))
            pct_val = _safe_float(row.get("日增长率"))
            if nav_val and nav_val > 0:
                return nav_val, (pct_val if pct_val is not None else 0.0), False
    except Exception:
        pass

    # 2. Fallback: closing price from K-line history
    try:
        hist_df = ak.fund_etf_hist_em(
            symbol=code,
            period="daily",
            start_date=compact_date,
            end_date=compact_date,
            adjust="",
        )
        if hist_df is not None and not hist_df.empty:
            row = hist_df.iloc[-1]
            close_val = _safe_float(row.get("收盘"))
            pct_val = _safe_float(row.get("涨跌幅"))
            if close_val and close_val > 0:
                return close_val, (pct_val if pct_val is not None else 0.0), True
    except Exception:
        pass

    # 3. Last fallback: spot snapshot (only for today's run)
    if spot_info and spot_info.get("close", 0.0) > 0:
        return spot_info["close"], spot_info.get("pct_change", 0.0), True

    return None, None, True


def load_previous_day_records(target_date: str) -> Dict[str, Dict[str, Any]]:
    """Load the most recent existing daily JSON strictly before target_date."""
    if not DAILY_DIR.exists():
        return {}
    candidates = sorted(
        p.stem for p in DAILY_DIR.glob("*.json") if p.stem < target_date
    )
    if not candidates:
        return {}
    prev_path = DAILY_DIR / f"{candidates[-1]}.json"
    try:
        with prev_path.open("r", encoding="utf-8") as f:
            data = json.load(f)
        return {item["code"]: item for item in data.get("items", []) if "code" in item}
    except Exception as exc:
        logger.warning("Could not read previous daily file %s: %s", prev_path.name, exc)
        return {}


def compute_record_with_split_guard(
    etf: Dict[str, Any],
    trade_date: str,
    shares_wan: float,
    nav: float,
    pct_change: float,
    is_estimated: bool,
    prev_record: Optional[Dict[str, Any]],
) -> Dict[str, Any]:
    """
    Implements Section 3.2 formula & Section 3.3 share-split anomaly protection:
      - If abs(shares / prev_shares - 1) > 30% and share_ratio * nav_ratio ≈ 1.0:
        normalize previous shares by split factor and mark split_adjusted = True.
    """
    split_adjusted = False
    share_change = 0.0

    if prev_record and prev_record.get("shares", 0) > 0 and prev_record.get("nav", 0) > 0:
        prev_shares = float(prev_record["shares"])
        prev_nav = float(prev_record["nav"])
        share_ratio = shares_wan / prev_shares
        if abs(share_ratio - 1.0) > 0.30:
            nav_ratio = nav / prev_nav
            product = share_ratio * nav_ratio
            if 0.85 <= product <= 1.15:
                split_factor = round(share_ratio * 2.0) / 2.0
                effective_factor = split_factor if split_factor > 0 else share_ratio
                comparable_prev = prev_shares * effective_factor
                share_change = shares_wan - comparable_prev
                split_adjusted = True
                logger.info(
                    "Split detected for %s on %s (factor=%.2f): adjusted share_change=%.2f万份",
                    etf["code"],
                    trade_date,
                    effective_factor,
                    share_change,
                )
            else:
                share_change = shares_wan - prev_shares
                logger.warning(
                    "Large share jump (>30%%) for %s on %s without inverse NAV move (share_ratio=%.3f, nav_ratio=%.3f)",
                    etf["code"],
                    trade_date,
                    share_ratio,
                    nav_ratio,
                )
        else:
            share_change = shares_wan - prev_shares

    # 万份 × 元/份 = 万元
    net_inflow_wan = share_change * nav
    # 万份 × 元/份 / 10000 = 亿元
    total_scale_yi = (shares_wan * nav) / 10000.0

    return {
        "code": etf["code"],
        "name": etf["name"],
        "market": etf["market"],
        "category": etf["category"],
        "track_group": etf["track_group"],
        "trade_date": trade_date,
        "shares": round(shares_wan, 2),
        "share_change": round(share_change, 2),
        "nav": round(nav, 4),
        "pct_change": round(pct_change, 2),
        "net_inflow_amount": round(net_inflow_wan, 2),
        "total_scale": round(total_scale_yi, 2),
        "is_estimated": bool(is_estimated),
        "split_adjusted": bool(split_adjusted),
    }


def collect_for_date(
    trade_date: str,
    pool: List[Dict[str, Any]],
    spot_map: Dict[str, Dict[str, float]],
    allow_spot_fallback: bool = False,
) -> Optional[Path]:
    logger.info("=== Collecting ETF capital flow for %s ===", trade_date)
    sse_shares = fetch_sse_shares(trade_date)
    szse_shares = fetch_szse_shares(trade_date)
    prev_records = load_previous_day_records(trade_date)

    items: List[Dict[str, Any]] = []
    skipped = 0

    for etf in pool:
        code = etf["code"]
        market = etf["market"]
        spot_info = spot_map.get(code) if allow_spot_fallback else None

        # 1. Resolve shares (万份)
        shares_wan: Optional[float] = None
        if market == "SH":
            shares_wan = sse_shares.get(code)
        else:
            shares_wan = szse_shares.get(code)

        if (shares_wan is None or shares_wan <= 0) and spot_info and spot_info.get("shares_wan", 0) > 0:
            shares_wan = spot_info["shares_wan"]

        # Section 3.3 Missing-data guard: never write fake 0 shares
        if shares_wan is None or shares_wan <= 0:
            logger.warning("[%s] %s shares unavailable on %s -> skipping", code, etf["name"], trade_date)
            skipped += 1
            continue

        # 2. Resolve NAV or fallback close price
        nav, pct_change, is_estimated = fetch_nav_and_price_for_etf(code, trade_date, spot_info)
        if nav is None or nav <= 0:
            logger.warning("[%s] %s NAV/price unavailable on %s -> skipping", code, etf["name"], trade_date)
            skipped += 1
            continue

        record = compute_record_with_split_guard(
            etf=etf,
            trade_date=trade_date,
            shares_wan=shares_wan,
            nav=nav,
            pct_change=pct_change or 0.0,
            is_estimated=is_estimated,
            prev_record=prev_records.get(code),
        )
        items.append(record)
        time.sleep(0.08)

    if not items:
        logger.warning("No valid ETF records collected for %s (skipped=%d). Skipping file write.", trade_date, skipped)
        return None

    DAILY_DIR.mkdir(parents=True, exist_ok=True)
    updated_at = now_bj().strftime("%Y-%m-%d %H:%M:%S")
    daily_payload = {
        "trade_date": trade_date,
        "updated_at": updated_at,
        "is_estimated": any(item["is_estimated"] for item in items),
        "items": items,
    }
    out_path = DAILY_DIR / f"{trade_date}.json"
    with out_path.open("w", encoding="utf-8") as f:
        json.dump(daily_payload, f, ensure_ascii=False, separators=(",", ":"))
    logger.info("Saved %s (%d items, %d skipped)", out_path, len(items), skipped)
    return out_path


def rebuild_summary_and_meta(pool: List[Dict[str, Any]]) -> None:
    """
    Rebuilds docs/summary/recent_60d.json and docs/meta.json from docs/daily/*.json.
    """
    DOCS_DIR.mkdir(parents=True, exist_ok=True)
    SUMMARY_DIR.mkdir(parents=True, exist_ok=True)

    # Ensure GitHub Pages serves cleanly without Jekyll processing
    (DOCS_DIR / ".nojekyll").touch(exist_ok=True)

    daily_files = sorted(DAILY_DIR.glob("*.json")) if DAILY_DIR.exists() else []
    available_dates = [p.stem for p in daily_files]
    latest_trade_date = available_dates[-1] if available_dates else ""
    updated_at = now_bj().strftime("%Y-%m-%d %H:%M:%S")

    recent_days: List[Dict[str, Any]] = []
    for path in daily_files[-60:]:
        try:
            with path.open("r", encoding="utf-8") as f:
                day_data = json.load(f)
            recent_days.append(
                {
                    "trade_date": day_data.get("trade_date", path.stem),
                    "is_estimated": bool(day_data.get("is_estimated", False)),
                    "items": day_data.get("items", []),
                }
            )
        except Exception as exc:
            logger.warning("Failed to read %s while building recent_60d.json: %s", path.name, exc)

    recent_payload = {
        "updated_at": updated_at,
        "latest_trade_date": latest_trade_date,
        "days": recent_days,
    }
    recent_path = SUMMARY_DIR / "recent_60d.json"
    with recent_path.open("w", encoding="utf-8") as f:
        json.dump(recent_payload, f, ensure_ascii=False, separators=(",", ":"))

    meta_payload = {
        "updated_at": updated_at,
        "latest_trade_date": latest_trade_date,
        "available_dates": list(reversed(available_dates)),
        "etf_pool": pool,
    }
    meta_path = DOCS_DIR / "meta.json"
    with meta_path.open("w", encoding="utf-8") as f:
        json.dump(meta_payload, f, ensure_ascii=False, indent=2)

    logger.info(
        "Rebuilt meta.json (%d dates) and recent_60d.json (%d days) in %s",
        len(available_dates),
        len(recent_days),
        DOCS_DIR,
    )


def _safe_float(value: Any) -> Optional[float]:
    if value is None:
        return None
    if isinstance(value, (int, float)):
        return None if (math.isnan(value) or math.isinf(value)) else float(value)
    text = str(value).strip().replace(",", "").replace("%", "")
    if not text or text in ("-", "--", "nan", "None"):
        return None
    try:
        v = float(text)
        return None if (math.isnan(v) or math.isinf(v)) else v
    except ValueError:
        return None


def main() -> None:
    global DOCS_DIR, DAILY_DIR, SUMMARY_DIR

    parser = argparse.ArgumentParser(description="Fetch daily A-share ETF capital flow JSONs")
    parser.add_argument("--date", type=str, default=None, help="Specific trading date YYYY-MM-DD")
    parser.add_argument("--backfill", type=int, default=0, help="Backfill recent N trading days")
    parser.add_argument("--docs-dir", type=str, default=None, help="Output docs directory path")
    parser.add_argument("--force", action="store_true", help="Run even if date is not in trade calendar")
    args = parser.parse_args()

    if args.docs_dir:
        DOCS_DIR = Path(args.docs_dir).resolve()
        DAILY_DIR = DOCS_DIR / "daily"
        SUMMARY_DIR = DOCS_DIR / "summary"

    pool = load_etf_pool()
    calendar = get_trading_dates_list()
    target_dates = resolve_target_dates(
        calendar=calendar,
        explicit_date=args.date,
        backfill_days=args.backfill,
        force=args.force,
    )

    if not target_dates:
        logger.info("Nothing to fetch. Exiting.")
        return

    today_str = now_bj().strftime("%Y-%m-%d")
    valid_past = [d for d in calendar if d <= today_str]
    latest_market_date = valid_past[-1] if valid_past else today_str

    spot_map = fetch_spot_snapshot()
    any_written = False
    for d in target_dates:
        allow_spot = (d == latest_market_date) or (d == target_dates[-1] and len(target_dates) == 1)
        if collect_for_date(d, pool, spot_map, allow_spot_fallback=allow_spot) is not None:
            any_written = True

    if any_written or (DAILY_DIR.exists() and any(DAILY_DIR.glob("*.json"))):
        rebuild_summary_and_meta(pool)
    else:
        # Ensure meta.json exists at least with etf_pool so endpoint is verifiable
        rebuild_summary_and_meta(pool)


if __name__ == "__main__":
    main()
