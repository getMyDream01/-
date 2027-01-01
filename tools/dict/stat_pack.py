#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import json, os, collections

def clean(s):
    if s is None: return ""
    s = str(s).replace("\r"," ").replace("\n"," ").replace("\t"," ")
    return " ".join(s.split())

ci = json.load(open(r"E:\dev\NovelDesk\tools\dict\src\ci.json", encoding="utf-8"))
old = json.load(open(r"E:\dev\NovelDesk\dict\zh-common.json", encoding="utf-8"))
old_words = {o["w"] for o in old}

rows = {}
for o in ci:
    w = clean(o.get("ci")); m = clean(o.get("explanation"))
    if not w or not m: continue
    if w not in rows: rows[w] = m
print("ci 去重有释义:", len(rows), " 与现有 zh-common 重合:", len(rows.keys() & old_words))

def pack(words):
    out = [{"w": w, "m": rows[w]} for w in words]
    body = json.dumps(out, ensure_ascii=False, separators=(",", ":"))
    return len(out), len(body.encode("utf-8"))

by_len = collections.defaultdict(list)
for w in rows: by_len[len(w)].append(w)

# 档位：长度区间；keep_old=是否排除现有包已有词
def stage(name, lens, drop_old):
    ws = [w for L in lens for w in by_len.get(L, [])]
    if drop_old: ws = [w for w in ws if w not in old_words]
    n, b = pack(ws)
    print(f"{name:28s} 条数={n:7d}  体积={b/1024/1024:5.2f} MB")

stage("仅双字(去旧)", [2], True)
stage("双+三字(去旧)", [2,3], True)
stage("双+三+四字(去旧)", [2,3,4], True)
stage("双+三字(含旧重复)", [2,3], False)
stage("双+三+四字(含旧重复)", [2,3,4], False)

# 释义长度裁剪：双+三字去旧，砍掉释义 >40 字 / <2 字
ws = [w for L in (2,3) for w in by_len.get(L, []) if w not in old_words]
ws2 = [w for w in ws if 2 <= len(rows[w]) <= 40]
n,b = pack(ws2)
print(f"双+三字(去旧,释义2~40字)     条数={n:7d}  体积={b/1024/1024:5.2f} MB")

# 释义样例质量：双字词释义长度分布
mlen = collections.Counter(min(len(rows[w]),30) for w in by_len[2])
print("双字词释义长度分布:", dict(sorted(mlen.items())))
