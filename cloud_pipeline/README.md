# A股 ETF 每日资金流向 · 云端数据管道

将 `cloud_pipeline/` 下的所有文件复制到你的 GitHub **Public（公开）** 仓库根目录，目录结构如下：

```text
你的仓库根目录/
├── etf_pool.json                     # 65 只精选宽基 + 行业龙头 ETF 监控池
├── requirements.txt                  # Python 依赖 (akshare, pandas, requests)
├── scripts/
│   └── fetch_etf_flow.py             # 采集计算 + 份额折算防护 + 静态 JSON 生成脚本
└── .github/
    └── workflows/
        └── daily_fetch.yml           # 定时采集 (北京时间 21:30 & 次日 09:00) + 手动触发
```

## 快速上线 3 步

1. **开启 Actions 写入权限**：仓库 `Settings → Actions → General → Workflow permissions` 选择 **Read and write permissions** 并保存。
2. **首次手动触发采集**：打开仓库 **Actions → Daily A-Share ETF Capital Flow Fetch → Run workflow**，`backfill_days` 可先填 `5`（抓取最近 5 个交易日），等待运行完成并自动生成 `docs/` 目录。
3. **开启 GitHub Pages**：仓库 `Settings → Pages → Build and deployment`，Source 选 `Deploy from a branch`，Branch 选 `main`，目录选 **`/docs`**，点击 Save。

## 接入 Android 客户端

待浏览器可访问 `https://<你的用户名>.github.io/<仓库名>/meta.json` 后：
打开「ETF资金流」App → 底部 **「自选设置」** → 填入 `https://<你的用户名>.github.io/<仓库名>/` → 点击 **「保存并同步云端」** 即可切换为真实每日数据。
