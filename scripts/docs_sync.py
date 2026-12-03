#!/usr/bin/env python3
"""文档与代码一致性检查。

用法：
  python scripts/docs_sync.py            # 只检查，不依赖 git 暂存区
  DOCS_SYNC_SKIP=1 git commit ...        # 跳过（留痕在提交信息里自行说明）

检查项：
  F0 docs/*.md 是否都在 docs/INDEX.md 登记
  F1 本次提交新增的决定，其「落点」列声明的文件是否都在暂存区
  F2 Runner.kt 的 Outcome 成员是否都出现在 ARCHITECTURE
  F3 Pack.kt 的字段是否都出现在 ARCHITECTURE §4
  F4 文档里引用的 *.kt 是否真实存在
  F5 core 子包目录是否都在 core/CLAUDE.md 列出
"""

import json
import os
import re
import subprocess
import sys
from pathlib import Path

try:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
except Exception:
    pass

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "docs"
ARCH = DOCS / "ARCHITECTURE.md"
CLAUDE = ROOT / "CLAUDE.md"
INDEX = DOCS / "INDEX.md"
DECISIONS = DOCS / "DECISIONS.md"

problems: list[str] = []
warnings: list[str] = []


def read(p: Path) -> str:
    return p.read_text(encoding="utf-8") if p.exists() else ""


def git(*args: str) -> str:
    r = subprocess.run(
        ["git", *args],
        cwd=ROOT,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    return r.stdout or ""


def check_index() -> None:
    idx = read(INDEX)
    for f in sorted(DOCS.glob("*.md")):
        if f.name == "INDEX.md":
            continue
        if f.name not in idx:
            problems.append(f"[F0] {f.name} 未在 docs/INDEX.md 登记")


def check_decision_landing() -> None:
    diff = git("diff", "--cached", "--unified=0", "--", "docs/DECISIONS.md")
    staged = set(git("diff", "--cached", "--name-only").split())
    for line in diff.splitlines():
        if not line.startswith("+"):
            continue
        row = line[1:].strip()
        if not row.startswith("| 20"):
            continue
        cells = [c.strip() for c in row.strip("|").split("|")]
        if len(cells) < 6:
            problems.append("[F1] 新决定缺「落点」列（应为 6 列）: " + row[:40])
            continue
        for path in re.findall(r"`([^`]+)`", cells[5]):
            if path in staged or any(s.endswith(path) for s in staged):
                continue
            problems.append(f"[F1] 决定声明的落点 {path} 不在本次提交里")


def check_outcome() -> None:
    arch = read(ARCH)
    runner = read(ROOT / "core/src/main/kotlin/dev/phoneagent/core/run/Runner.kt")
    m = re.search(r"enum class Outcome\s*\{(.*?)\}", runner, re.S)
    if not m:
        return
    for name in re.findall(r"\b[A-Z][A-Z_]{2,}\b", m.group(1)):
        if name not in arch:
            problems.append(f"[F2] Outcome.{name} 未在 docs/ARCHITECTURE.md 出现")


def check_pack_fields() -> None:
    arch = read(ARCH)
    pack = read(ROOT / "core/src/main/kotlin/dev/phoneagent/core/pack/Pack.kt")
    for field in sorted(set(re.findall(r"^\s+val (\w+):", pack, re.M))):
        if field not in arch:
            problems.append(f"[F3] Pack/Step 字段 {field} 未在 ARCHITECTURE §4 出现")


def check_kt_refs() -> None:
    search_roots = [ROOT / "core/src", ROOT / "app/src"]
    for md in (ARCH, CLAUDE, DOCS / "CONDUCTOR.md", DOCS / "STATE.md"):
        text = read(md)
        for name in sorted(set(re.findall(r"([A-Za-z][A-Za-z0-9]+\.kt)", text))):
            if not any(p.name == name for root in search_roots for p in root.rglob(name)):
                problems.append(f"[F4] {md.name} 引用的 {name} 不存在")


def check_core_packages() -> None:
    base = ROOT / "core/src/main/kotlin/dev/phoneagent/core"
    text = read(ROOT / "core/CLAUDE.md")
    for d in sorted(p.name for p in base.iterdir() if p.is_dir()):
        if f"`{d}/`" not in text and f"`{d}`" not in text:
            problems.append(f"[F5] core 子包 {d}/ 未在 core/CLAUDE.md 列出")


def check_registry_names() -> None:
    """F6: every registered finder/expectation/action name appears in ARCHITECTURE."""
    arch = read(ARCH)
    builtins = read(ROOT / "core/src/main/kotlin/dev/phoneagent/core/ext/Builtins.kt")
    names = set(re.findall(r'^\s*"([a-zA-Z]+)" to ', builtins, re.M))
    for name in sorted(names):
        if name not in arch:
            problems.append(f"[F6] 注册名 {name} 未在 docs/ARCHITECTURE.md 出现")


def check_pack_coordinates() -> None:
    """F10: a pack may only pin a coordinate together with a written reason.

    通用性是项目的前提（ARCHITECTURE §1：同一任务包要适应不同机型/主题/分身）。坐标会随机型变，
    所以包里的 `at` 必须显式写 `"why"`：为什么这条只能用坐标、用树/OCR 做不到什么。
    """
    for path in sorted((ROOT / "packs").glob("*.json")):
        try:
            data = json.loads(read(path))
        except Exception as e:  # noqa: BLE001 - a broken pack is F3's problem, not ours
            problems.append(f"[F10] {path.name} 不是合法 JSON：{e}")
            continue

        def walk(node, where: str) -> None:
            if isinstance(node, dict):
                if "at" in node and not str(node.get("why") or "").strip():
                    problems.append(f"[F10] {path.name} {where}: 用了坐标 at 但没写 why")
                for k, v in node.items():
                    walk(v, f"{where}.{k}" if where else k)
            elif isinstance(node, list):
                for i, v in enumerate(node):
                    walk(v, f"{where}[{i}]")

        walk(data, "")


def check_state_touched() -> None:
    """F7: code under core/ changed but STATE.md did not (warning only)."""
    staged = git("diff", "--cached", "--name-only").split()
    if not staged:
        return
    code = [p for p in staged if p.startswith("core/") and p.endswith(".kt")]
    if code and "docs/STATE.md" not in staged:
        warnings.append(f"[F7] 改了 {len(code)} 个 core 源码文件，但 docs/STATE.md 没动")


def check_doc_shrink() -> None:
    """F9: DECISIONS only grows; STATE shrinking more than it grows is suspicious."""
    for line in git("diff", "--cached", "--numstat").splitlines():
        parts = line.split("\t")
        if len(parts) != 3:
            continue
        added, deleted, path = parts
        if not added.isdigit() or not deleted.isdigit():
            continue
        if path == "docs/DECISIONS.md" and int(deleted) > 0:
            problems.append(f"[F9] docs/DECISIONS.md 删了 {deleted} 行；它只追加，改动请新增一行")
        if path == "docs/STATE.md" and int(deleted) > int(added):
            warnings.append(f"[F9] docs/STATE.md 删 {deleted} 行、加 {added} 行，确认不是误删历史")


def main() -> int:
    if os.environ.get("DOCS_SYNC_SKIP"):
        print("[docs-sync] 跳过（DOCS_SYNC_SKIP 已设置）")
        return 0
    check_index()
    check_decision_landing()
    check_outcome()
    check_pack_fields()
    check_kt_refs()
    check_core_packages()
    check_registry_names()
    check_pack_coordinates()
    check_state_touched()
    check_doc_shrink()
    if warnings:
        print(f"[docs-sync] {len(warnings)} 条警告：")
        for w in warnings:
            print("  " + w)
    if not problems:
        print("[docs-sync] 通过")
        return 0
    print(f"[docs-sync] 发现 {len(problems)} 处不一致：")
    for p in problems:
        print("  " + p)
    print("\n改文档，或在 DECISIONS 的「落点」列里写清；紧急提交可 DOCS_SYNC_SKIP=1。")
    return 1


if __name__ == "__main__":
    sys.exit(main())
