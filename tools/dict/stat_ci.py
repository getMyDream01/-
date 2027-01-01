#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import json, os, re, collections, sys

src = r"E:\dev\NovelDesk\tools\dict\src\ci.json"
raw = open(src, encoding="utf-8").read()
data = json.loads(raw)
print("原始条数:", len(data))

def clean(s):
    if s is None: return ""
    s = str(s).replace("\r"," ").replace("\n"," ").replace("\t"," ")
    return " ".join(s.split())

rows = []
empty_w = empty_m = 0
for o in data:
    w = clean(o.get("ci"))
    m = clean(o.get("explanation"))
    if not w: empty_w += 1; continue
    if not m: empty_m += 1
    rows.append((w, m))

print("空词:", empty_w, " 空释义:", empty_m)

# 词长分布
lens = collections.Counter(len(w) for w,_ in rows)
print("词长分布:", dict(sorted(lens.items())))

# 去重
seen = {}
dup = 0
for w,m in rows:
    if w in seen:
        dup += 1
        if not seen[w] and m: seen[w]=m
    else:
        seen[w]=m
print("重复:", dup, " 去重后:", len(seen))

# 释义长度
mlen = collections.Counter()
for _,m in seen.items():
    mlen[min(len(m),40)] += 1

# 成品紧凑 JSON 预估（全部去重）
out = [{"w":w,"m":m} for w,m in seen.items() if m]
body = json.dumps(out, ensure_ascii=False, separators=(",",":"))
print("有释义条目:", len(out), " 全量成品字节:", len(body.encode("utf-8")))

# 仅双字词
two = [{"w":w,"m":m} for w,m in seen.items() if len(w)==2 and m]
body2 = json.dumps(two, ensure_ascii=False, separators=(",",":"))
print("双字词:", len(two), " 双字成品字节:", len(body2.encode("utf-8")))

# 双+三字
two3 = [{"w":w,"m":m} for w,m in seen.items() if 2<=len(w)<=3 and m]
body23 = json.dumps(two3, ensure_ascii=False, separators=(",",":"))
print("双+三字:", len(two3), " 成品字节:", len(body23.encode("utf-8")))

# 样例
print("\n--- 样例 ---")
for w,m in list(seen.items())[:8]:
    print(f"{w} => {m[:40]}")

# 正文常见词命中
test = ["县城","海湾","要塞","蓬莱","狄公","一行","日落","时分","外国","通商","事务",
        "城乡","德化","农事","狱讼","巡逻","礼仪","香客","商贩","西洋","南洋","东洋",
        "耳目","服饰","孔庙","衙门","大门","长廊","栅栏","大鼓","铜锣","衙丁","日落时分",
        "外国通商","寻常","街道","行人","水手","船匠","和尚","感慨","月色","衙门"]
hit = [t for t in test if t in seen]
miss = [t for t in test if t not in seen]
print("\n命中(%d):"%len(hit), hit)
print("未中(%d):"%len(miss), miss)
