#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
离线词典成品转换脚本（悦听 / NovelDesk 字典离线词包用）

上游开源词典（JSON / CSV） -> 成品 JSON：[{"w": 词, "m": 释义}, ...]
App 端只下载这份成品 JSON，按 Regu.parseDictText 的格式解析，不再依赖上游字段。

支持的上游格式（--format），可重复 --src 合并多个文件：
  zh-idiom  mapull/chinese-dictionary 的 idiom.json（标准 JSON 数组，MIT）
            字段：word / pinyin / explanation
  zh-char   mapull/chinese-dictionary 的 character/common/char_common_detail.json
            （裸对象序列，首尾无 []；MIT）字段：char / pronunciations[].explanations[].content
  zh-ci     pwxcoo/zscn chinese-xinhua 的 ci.json（词语，MIT；数据源自网络抓取整理）
            字段：ci / explanation
  en-ecdict skywind3000/ECDICT 的 ecdict.csv（CC-BY-4.0，76 万基础版）
            字段：word / phonetic / definition(英) / translation(中) / ... / frq(词频)
            释义优先中文 translation，为空再退英文 definition；有中文优先，再按词频升序裁剪。

用法示例：
  # 汉语：成语 + 常用字解释合并
  python convert_dict.py --format zh-idiom --src idiom.json --format zh-char \
      --src char_common_detail.json --out zh-common.json --max 60000

  # 英汉（优先有中文释义、常用词在前）
  python convert_dict.py --format en-ecdict --src ecdict.csv --out en-zh.json --max 50000

输出统计：末尾打印 词条数 / 字节数，把这两个值填回 App 的 Regu.dictCatalog()
（entryCount / sizeBytes），并把成品 JSON 上传 CDN 后回填 url。
"""

import argparse
import csv
import json
import os
import sys


def clean(s):
    if s is None:
        return ""
    s = str(s)
    for lit in ("\\n", "\\r", "\\t"):
        s = s.replace(lit, " ")
    s = s.replace("\r", " ").replace("\n", " ").strip()
    return " ".join(s.split())


def load_json_loose(path):
    """先按标准 JSON 解析；失败则按裸对象序列（首尾无 []、带尾逗号）逐个 raw_decode。"""
    with open(path, "r", encoding="utf-8") as f:
        raw = f.read()
    try:
        data = json.loads(raw)
        return data if isinstance(data, list) else [data]
    except json.JSONDecodeError:
        dec = json.JSONDecoder()
        i, out = 0, []
        while i < len(raw):
            while i < len(raw) and raw[i] in " \t\r\n,":
                i += 1
            if i >= len(raw):
                break
            obj, j = dec.raw_decode(raw, i)
            out.append(obj)
            i = j
        return out


def parse_zh_idiom(path):
    rows = []
    for o in load_json_loose(path):
        if not isinstance(o, dict):
            continue
        w = clean(o.get("word"))
        m = clean(o.get("explanation"))
        py = clean(o.get("pinyin"))
        if py:
            m = f"{py}  {m}" if m else py
        if w:
            rows.append((w, m))
    return rows


def parse_zh_ci(path):
    rows = []
    for o in load_json_loose(path):
        if not isinstance(o, dict):
            continue
        w = clean(o.get("ci"))
        m = clean(o.get("explanation"))
        if w:
            rows.append((w, m))
    return rows


def parse_zh_char(path):
    rows = []
    for o in load_json_loose(path):
        if not isinstance(o, dict):
            continue
        w = clean(o.get("char"))
        parts, py_all = [], []
        for pr in o.get("pronunciations", []) or []:
            py = clean(pr.get("pinyin"))
            if py:
                py_all.append(py)
            for ex in pr.get("explanations", []) or []:
                c = clean(ex.get("content"))
                if c:
                    parts.append(c)
        m = "；".join(dict.fromkeys(parts))
        py = " ".join(py_all)
        if py:
            m = f"{py}  {m}" if m else py
        if w:
            rows.append((w, m))
    return rows


def parse_en_ecdict(path):
    rows = []
    with open(path, "r", encoding="utf-8", newline="") as f:
        reader = csv.DictReader(f)
        for o in reader:
            w = clean(o.get("word"))
            zh = clean(o.get("translation"))
            en = clean(o.get("definition"))
            m = zh if zh else en
            if not w:
                continue
            try:
                frq = int(clean(o.get("frq")))
            except ValueError:
                frq = 0
            if frq <= 0:
                frq = 10 ** 9  # 未标注词频视为未知，排到有词频的常用词之后
            # 有中文释义优先；同组按词频升序（frq 小 = 常用）
            rows.append((w, m, 0 if zh else 1, frq))
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--format", action="append",
                    choices=["zh-idiom", "zh-char", "zh-ci", "en-ecdict"])
    ap.add_argument("--src", action="append", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--max", type=int, default=0, help="最多保留词条数，0 不裁剪")
    ap.add_argument("--min-len", type=int, default=1, help="词条最小长度，默认 1")
    ap.add_argument("--max-len", type=int, default=0, help="词条最大长度，0 不限制")
    ap.add_argument("--min-mean", type=int, default=0, help="释义最小长度，0 不限制")
    ap.add_argument("--max-mean", type=int, default=0, help="释义最大长度，0 不限制")
    ap.add_argument("--exclude-old", default="", help="旧成品 JSON，剔除其中已有的词（可选）")
    args = ap.parse_args()

    formats = args.format or ["en-ecdict"]
    if len(formats) != len(args.src):
        raise SystemExit("--format 数量要与 --src 一致（每对一个文件）")

    zh_rows, en_rows = [], []
    for fmt, src in zip(formats, args.src):
        if fmt == "zh-idiom":
            zh_rows += parse_zh_idiom(src)
        elif fmt == "zh-char":
            zh_rows += parse_zh_char(src)
        elif fmt == "zh-ci":
            zh_rows += parse_zh_ci(src)
        elif fmt == "en-ecdict":
            en_rows += parse_en_ecdict(src)

    old_words = set()
    if args.exclude_old:
        for o in load_json_loose(args.exclude_old):
            if isinstance(o, dict) and o.get("w"):
                old_words.add(clean(o.get("w")))

    def keep(w, m):
        if len(w) < args.min_len:
            return False
        if args.max_len and len(w) > args.max_len:
            return False
        if not m:
            return False
        if args.min_mean and len(m) < args.min_mean:
            return False
        if args.max_mean and len(m) > args.max_mean:
            return False
        if w in old_words:
            return False
        return True

    seen, out = set(), []
    skipped = 0

    if en_rows:
        # 有中文优先，词频升序；去空释义、按 w 去重
        en_rows.sort(key=lambda r: (r[2], r[3]))
        for w, m, _, _ in en_rows:
            if len(w) < args.min_len or not m or w in seen:
                skipped += 1 if not m else 0
                continue
            seen.add(w)
            out.append({"w": w, "m": m})
            if args.max and len(out) >= args.max:
                break
    else:
        for w, m in zh_rows:
            if not keep(w, m):
                skipped += 1
                continue
            if w in seen:
                continue
            seen.add(w)
            out.append({"w": w, "m": m})
            if args.max and len(out) >= args.max:
                break

    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, separators=(",", ":"))

    size = os.path.getsize(args.out)
    print(f"entries={len(out)}  skipped={skipped}  bytes={size}")
    print(f"回填 Regu.dictCatalog()：entryCount={len(out)}, sizeBytes={size}")


if __name__ == "__main__":
    sys.exit(main())
