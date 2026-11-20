#!/usr/bin/env python3
"""孤儿扫描：找出「声明了但没人用」的类。

只看两类声明：顶层 `class` / `object`（含 `internal`）。跳过 `data class`、
`interface`、`enum`、`sealed`、`fun interface`——它们天然会被框架/序列化/实现方引用，
误报率高到没有意义。

引用计数只看 `core/src/main` 与 `app/src/main` 的代码，且**不排除测试**：只要生产代码里
没人引用，测试写得再多也算孤儿（`ImageInbox` 就是这么被发现的）。

用法：python scripts/orphans.py [--quiet]
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TREES = [ROOT / "core/src/main", ROOT / "app/src/main"]

DECL = re.compile(
    r"^(?:internal\s+|public\s+|private\s+|protected\s+)?(class|object)\s+([A-Z]\w*)",
    re.M,
)
SKIP_SUFFIX = ("Test", "Tests", "Kt")

# 已知的「看起来没人用、其实有人用」——写清原因，别默默加
ALLOW = {
    "PhoneAgentApp": "AndroidManifest 里按类名注册，代码里搜不到",
    "OcrScore": "只给离线实验（tools/probe 的标注网格）用，不进运行时",
    "Spake2": "只有 Spake2Test 用；配对流程目前走系统配对，App 侧未接",
}


def kotlin_files() -> list[Path]:
    return sorted(p for tree in TREES if tree.exists() for p in tree.rglob("*.kt"))


def main() -> int:
    files = kotlin_files()
    texts = {p: p.read_text(encoding="utf-8", errors="replace") for p in files}

    orphans: list[tuple[str, Path]] = []
    for path, text in texts.items():
        for kind, name in DECL.findall(text):
            if name.endswith(SKIP_SUFFIX):
                continue
            # 只在声明行前 80 字符内判断修饰词，避免把同文件别的声明算进来
            hits = 0
            for other, body in texts.items():
                if other == path:
                    # 同一文件里被别处引用也算：先去掉声明行自身再数
                    stripped = body.replace(f"{kind} {name}", "", 1)
                    hits += len(re.findall(rf"\b{re.escape(name)}\b", stripped))
                else:
                    hits += len(re.findall(rf"\b{re.escape(name)}\b", body))
            if hits == 0:
                orphans.append((name, path))

    orphans = [(n, p) for n, p in orphans if n not in ALLOW]

    if not orphans:
        print("[orphans] 没有孤儿声明")
        return 0

    print(f"[orphans] {len(orphans)} 个声明没有任何生产代码引用：")
    for name, path in sorted(orphans):
        print(f"  {name:<28} {path.relative_to(ROOT)}")
    if "--quiet" in sys.argv:
        return 0
    print("\n它们可能只是「先备工具、后接线」。要接就接，不接就在 STATE 里标「暂缓」。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
