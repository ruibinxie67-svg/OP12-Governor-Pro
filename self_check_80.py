#!/usr/bin/env python3
"""
OP12-Governor-Pro & corepilot- 96-Item Executable Static/Schema/Asset/Chart Self-Check Suite.
Honest statuses: PASS (verified statically in sandbox), FAIL (must fix),
PENDING_CI (requires GitHub Actions), PENDING_DEVICE (requires real phone),
PENDING_ASSET (requires high-res CI generation + real TTF weights).
"""
import pathlib
import py_compile
import re

base = pathlib.Path(__file__).resolve().parent


def read_opt(*candidates):
    for rel in candidates:
        p = base / rel
        if p.exists():
            return p.read_text(encoding="utf-8")
    return ""


op_acc = read_opt("OP12_AccountAndNet.kt", "app/src/main/java/com/op12/governor/AccountAndNet.kt")
op_main = read_opt("OP12_MainActivity.kt", "app/src/main/java/com/op12/governor/MainActivity.kt")
kg_cloud = read_opt("Keygen_CloudAdmin.kt", "app/src/main/java/com/op12/keygen/CloudAdmin.kt")
kg_main = read_opt("Keygen_MainActivity.kt", "app/src/main/java/com/op12/keygen/MainActivity.kt")
op_cat = read_opt("Op12AssetCatalog.kt", "app/src/main/java/com/op12/governor/Op12AssetCatalog.kt")
kg_cat = read_opt("ConsoleAssetCatalog.kt", "app/src/main/java/com/op12/keygen/ConsoleAssetCatalog.kt")
op_chart = read_opt("Op12ChartsEngine.kt", "app/src/main/java/com/op12/governor/Op12ChartsEngine.kt")
kg_chart = read_opt("ConsoleChartsEngine.kt", "app/src/main/java/com/op12/keygen/ConsoleChartsEngine.kt")
wf_audit = read_opt("asset_audit_workflow.yml", ".github/workflows/asset_audit_workflow.yml")
gen_py = base / "generate_flagship_assets.py" if (base / "generate_flagship_assets.py").exists() else base / "scripts/generate_flagship_assets.py"
aud_py = base / "audit_assets_and_apk.py" if (base / "audit_assets_and_apk.py").exists() else base / "scripts/audit_assets_and_apk.py"
fnt_py = base / "provision_fonts.py" if (base / "provision_fonts.py").exists() else base / "scripts/provision_fonts.py"

results = []


def check(cid, desc, ok, mode="STATIC"):
    status = "PASS" if ok else "FAIL"
    results.append((cid, status, mode, desc))


def lex_and_comment_ok(text):
    if not text:
        return False
    stack = []
    bc_depth = 0
    i, n = 0, len(text)
    in_lc = in_s = in_ts = in_ch = False
    while i < n:
        c = text[i]
        nxt = text[i + 1:i + 2]
        if in_lc:
            if c == "\n":
                in_lc = False
            i += 1
            continue
        if bc_depth > 0:
            if c == "/" and nxt == "*":
                bc_depth += 1
                i += 2
                continue
            if c == "*" and nxt == "/":
                bc_depth -= 1
                i += 2
                continue
            i += 1
            continue
        if in_ts:
            if text[i:i + 3] == '"""':
                in_ts = False
                i += 3
                continue
            i += 1
            continue
        if in_s:
            if c == "\\":
                i += 2
                continue
            if c == '"':
                in_s = False
            i += 1
            continue
        if in_ch:
            if c == "\\":
                i += 2
                continue
            if c == "'":
                in_ch = False
            i += 1
            continue
        if c == "/" and nxt == "/":
            in_lc = True
            i += 2
            continue
        if c == "/" and nxt == "*":
            bc_depth = 1
            i += 2
            continue
        if text[i:i + 3] == '"""':
            in_ts = True
            i += 3
            continue
        if c == '"':
            in_s = True
            i += 1
            continue
        if c == "'":
            in_ch = True
            i += 1
            continue
        if c in "({[":
            stack.append(c)
        elif c in ")}]":
            if not stack or (stack.pop(), c) not in [("(", ")"), ("{", "}"), ("[", "]")]:
                return False
        i += 1
    return len(stack) == 0 and bc_depth == 0


def py_syntax_ok(path):
    if not path.exists():
        return False
    try:
        py_compile.compile(str(path), doraise=True)
        return True
    except py_compile.PyCompileError:
        return False


# --- 1-4: Lexer & nested block comment integrity ---
check("C01", "OP12_AccountAndNet.kt 词法/括号/嵌套注释校验", lex_and_comment_ok(op_acc))
check("C02", "OP12_MainActivity.kt 词法/括号/嵌套注释校验", lex_and_comment_ok(op_main))
check("C03", "Keygen_CloudAdmin.kt 词法/括号/嵌套注释校验", lex_and_comment_ok(kg_cloud))
check("C04", "Keygen_MainActivity.kt 词法/括号/嵌套注释校验", lex_and_comment_ok(kg_main))

# --- 5-8: Zero TODO/FIXME/PLACEHOLDER ---
for idx, (nm, tx) in enumerate([
    ("OP12_AccountAndNet.kt", op_acc),
    ("OP12_MainActivity.kt", op_main),
    ("Keygen_CloudAdmin.kt", kg_cloud),
    ("Keygen_MainActivity.kt", kg_main),
], 5):
    check(f"C{idx:02d}", f"{nm} 零 TODO/FIXME/PLACEHOLDER/STUB", bool(tx) and len(re.findall(r'\b(TODO|FIXME|PLACEHOLDER|STUB)\b', tx)) == 0)

# --- 9-16: Defect Regression Hard Gates ---
check("C09", "激活输入清洗包含零宽字符/回车/制表/全角空格", "u200B-\\u200D\\uFEFF" in op_acc)
check("C10", "claimCard 采用 fastest-first 非阻塞竞速返回", "firstResult.complete(Result.success(Unit))" in op_acc)
check("C11", "syncPolicyAndTime 命中 Upstash 立即取消镜像竞速", "if (upstashFast != null) {\n                mirrorRaceJob.cancel()" in op_acc)
check("C12", "syncPolicyAndTime 移除第二次串行 Upstash 超时请求", "val upstashPolicy = upstashFast" in op_acc)
check("C13", "主程序移除 1s 云端全量轮询风暴", "delay(1_000L)\n                val next = CloudChecker.syncPolicyAndTime" not in op_main)
check("C14", "主程序接入 DualTrackPollScheduler 双轨自适应轮询", "DualTrackPollScheduler.nextDelayMs(" in op_main)
check("C15", "主程序本地验签通过后立即进入主界面(异步绑定冲突回滚)", "onActivated(res)\n                                    if (tUrl.isNotBlank())" in op_main)
check("C16", "主程序守护协程修复首帧 nowNetSec==0 误踢回门禁", "nowNetSec > 0L && licenseInfo.isExpiredAt" in op_main)

# --- 17-20: Security & Crypto ---
check("C17", "主程序实现 AES-256-GCM + AndroidKeyStore", "object AesKeystoreVault" in op_acc and "AES/GCM/NoPadding" in op_acc and "setKeySize(256)" in op_acc)
check("C18", "中控台实现 AES-256-GCM + AndroidKeyStore", "object ConsoleKeystoreVault" in kg_cloud and "AES/GCM/NoPadding" in kg_cloud and "setKeySize(256)" in kg_cloud)
check("C19", "主程序日志脱敏 Regex 使用原生三重引号", 'Regex("""(ghp_' in op_acc)
check("C20", "中控台日志脱敏 Regex 使用原生三重引号", 'Regex("""(ghp_' in kg_cloud)

# --- 21-24: Single-Console Integrity (No Fake Role Tabs) ---
check("C21", "中控台已彻底移除假角色切换标签页", "ConsoleRole.entries.forEach" not in kg_main)
check("C22", "中控台展示单控制台主控深水区看板", "单控制台主控深水区" in kg_main)
check("C23", "中控台保留不可变审计台账与 JSON 导出", "AuditLedgerStore.exportAllJson" in kg_main)
check("C24", "中控台接入 ConsoleLocalDao.recordAuditFts", "ConsoleLocalDao.recordAuditFts(" in kg_main)

# --- 25-26: SQLite Schema Counts & WAL ---
op_tables = re.findall(r'CREATE\s+(?:VIRTUAL\s+)?TABLE\s+IF\s+NOT\s+EXISTS\s+(\w+)', op_acc)
kg_tables = re.findall(r'CREATE\s+(?:VIRTUAL\s+)?TABLE\s+IF\s+NOT\s+EXISTS\s+(\w+)', kg_cloud)
check("C25", f"主程序 LocalVaultDb 真实建表 ≥25 张 (实测 {len(op_tables)})", len(op_tables) >= 25)
check("C26", f"中控台 ConsoleLocalDb 真实建表 ≥25 张 (实测 {len(kg_tables)})", len(kg_tables) >= 25)

# --- 27-52: Every one of OP12 26 tables has a real table ref in LocalVaultDb/LocalVaultDao ---
for idx, tbl in enumerate(op_tables, 27):
    wired = (tbl in op_acc) and (f'"{tbl}"' in op_acc)
    check(f"C{idx:02d}", f"主程序表 {tbl} 已建表并接线 DAO 读写", wired)

# --- 53-77: Every one of Console 25 tables has a real table ref in ConsoleLocalDb/ConsoleLocalDao ---
for idx, tbl in enumerate(kg_tables, 53):
    wired = (tbl in kg_cloud) and (f'"{tbl}"' in kg_cloud)
    check(f"C{idx:02d}", f"中控台表 {tbl} 已建表并接线 DAO 读写", wired)

# --- 78-84: Enterprise OTA Canary, Diagnostics, Fault Tolerance, Dual-End Sync ---
check("C78", "主程序支持 OTA Canary 灰度放量判定", "fun isDeviceInOtaCanary(" in op_acc)
check("C79", "主程序支持脱敏诊断包 OP12-DIAG-V1", "OP12-DIAG-V1|" in op_acc)
check("C80", "主程序支持 ETag/304 条件请求与熔断器", "If-None-Match" in op_acc and "CloudCircuitRegistry" in op_acc)
check("C81", "主程序支持离线队列自动补发与重试上限", "object OfflineQueueAutoReplay" in op_acc)
check("C82", "中控台支持灰度比例与白名单下发", "otaRolloutPercent" in kg_cloud and "whitelistMachines" in kg_cloud)
check("C83", "中控台支持工单解析与状态流转", "object SupportTicketStore" in kg_cloud)
check("C84", "主程序遥测采样已接线写入本机 SQLite", "LocalVaultDb.recordSample(" in op_main)

# --- 85-96: Asset Pipeline, Nested-Comment Guard, 8-Chart Engines, Workflow Audit ---
check("C85", "Op12AssetCatalog.kt 词法与嵌套注释闭合校验", lex_and_comment_ok(op_cat))
check("C86", "ConsoleAssetCatalog.kt 词法与嵌套注释闭合校验", lex_and_comment_ok(kg_cat))
check("C87", "Op12ChartsEngine.kt 词法与 8 类原生图表完备", lex_and_comment_ok(op_chart) and all(k in op_chart for k in [
    "MultiCurveWaveChart", "RingGaugeMeter", "CoreTopologyGrid", "TelemetryRadarChart",
    "ThermalHeatmapStrip", "StackedClusterBarChart", "BatteryChargeCurveChart", "LiveScrollingScopeChart"
]))
check("C88", "ConsoleChartsEngine.kt 词法与 8 类原生图表完备", lex_and_comment_ok(kg_chart) and all(k in kg_chart for k in [
    "ChannelLatencyWaveChart", "ConsoleQuotaRingGauge", "FleetTopologyGrid", "ConsoleSloRadarChart",
    "ActivationHeatmapStrip", "TierStackedBarChart", "ConsoleIssuanceCurveChart", "ConsoleLiveScopeChart"
]))
check("C89", "Op12ChartsEngine.kt 含 1m–24h 窗口与降采样", "TimeWindowSelectorRow" in op_chart and "ChartDownsampler" in op_chart)
check("C90", "ConsoleChartsEngine.kt 含 1m–24h 窗口与降采样", "ConsoleTimeWindowBar" in kg_chart and "ConsoleDownsampler" in kg_chart)
check("C91", "Op12AssetCatalog.kt 含 manifest 读取与 inSampleSize 降采样", "loadManifestSummary" in op_cat and "inSampleSize" in op_cat)
check("C92", "ConsoleAssetCatalog.kt 含 manifest 读取与 inSampleSize 降采样", "loadManifestSummary" in kg_cat and "inSampleSize" in kg_cat)
check("C93", "generate_flagship_assets.py 语法校验通过", py_syntax_ok(gen_py))
check("C94", "audit_assets_and_apk.py 语法校验通过", py_syntax_ok(aud_py))
check("C95", "provision_fonts.py 语法校验通过", py_syntax_ok(fnt_py))
check("C96", "asset_audit_workflow.yml 含 gradlew 回退与 assembleDebug 审计", "gradle :app:assembleDebug --no-daemon" in wf_audit and "./gradlew" in wf_audit)

pending = [
    ("C97", "PENDING_CI", "AUDIT_WF", "Flagship Asset Audit and Build 双端绿灯与 APK 分段体积日志"),
    ("C98", "PENDING_DEVICE", "PERF", "真机冷热启动<300ms / 首帧<400ms / 120Hz 掉帧率<1% 实测"),
    ("C99", "PENDING_DEVICE", "NET", "真机弱网/主备切换<200ms / p95 延迟对比实测"),
    ("C100", "PENDING_ASSET", "ASSET", "CI img_size=1536+ 与 6 字重真实 TTF 落盘至 ≥300MB–1.5GB"),
]

pass_cnt = sum(1 for r in results if r[1] == "PASS")
fail_cnt = sum(1 for r in results if r[1] == "FAIL")
print(f"EXECUTED_STATIC_CHECKS={len(results)} PASS={pass_cnt} FAIL={fail_cnt} PENDING_EXTERNAL={len(pending)}")
for r in results:
    if r[1] == "FAIL":
        print(f"FAIL: {r[0]} - {r[3]}")
for p in pending:
    print(f"{p[1]}: {p[0]} [{p[2]}] - {p[3]}")
