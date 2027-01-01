# 离线词包生成流程（悦听字典）

App 端只下载**成品 JSON**：`[{"w": "词", "m": "释义"}, ...]`，由本目录脚本把上游开源词典转好，
托管到自有 CDN（jsDelivr / Gitee Release / 自有对象存储均可），App 字典页目录列出 → 下载 → 校验解析 → 安装。

## 上游词典与协议

| 包 | 上游 | 协议 | 说明 |
|---|---|---|---|
| 汉语常用词 `zh-common` | [mapull/chinese-dictionary](https://github.com/mapull/chinese-dictionary) | MIT | 字 / 高频词 / 成语释义，字段 word / pinyin / explanation |
| 汉语备用 | [pwxcoo/chinese-xinhua](https://github.com/pwxcoo/chinese-xinhua) | MIT | 1.6 万汉字、26.4 万词语、3.2 万成语，字段 word / explanation |
| 英汉词典 `en-zh` | [skywind3000/ECDICT](https://github.com/b40yd/ECDICT) | CC-BY-4.0 | 76 万条，CSV，字段 word / translation(中) / definition(英) |
| 汉英备用 | [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cedict) | CC BY-SA 4.0 | 衍生须同协议，上架前确认署名 |

> GitHub raw / release 国内可达性不稳，可用 jsDelivr（`https://cdn.jsdelivr.net/gh/用户/仓库@分支/路径`）或 Gitee 镜像拉上游。

## 生成成品

```bash
# 汉语（mapull 版）
python tools/dict/convert_dict.py --format zh-mapull \
    --src words.json --out zh-common.json --max 60000

# 英汉（ECDICT 版，释义优先中文 translation）
python tools/dict/convert_dict.py --format en-ecdict \
    --src stardict.csv --out en-zh.json --max 80000
```

脚本做的清洗：去空释义、按 `w` 去重（保留首条）、可选条数上限 / 最小词长；
`m` 内换行已压成空格，避免破坏 JSON 行结构。

## 回填 App

1. 把 `zh-common.json` / `en-zh.json` 上传 CDN，拿到可直连下载的 URL。
2. 打开 `shared/src/commonMain/kotlin/com/king/novels/Regu.kt` 的 `dictCatalog()`，按脚本结尾打印的统计回填：
   - `url`：成品 JSON 直链
   - `sizeBytes`：字节数（下载进度条用，拿不到 Content-Length 时 total 回退此值）
   - `entryCount`：词条数（字典页展示用）
3. 第一版**未强制 SHA-256 校验**（自用、CDN 可信）；如需加固，可在 catalog 加 `sha256` 字段，
   下载落盘后比对，再接 `installDictPack`。

## 解析格式约定

- 成品为 JSON 数组，元素 `{"w": 词, "m": 释义}`；`parseDictText` 同时兼容 `word` / `mean` 键。
- 词条落盘 `dict/<id>.json`，清单 `dictPacks`；目录包 id 固定为 `zh-common` / `en-zh`，
  便于按 id 删除与版本比对。
