# OP12 双端商业旗舰架构与运维手册

## 1. 系统拓扑与仓库映射
- **【主程序】** `OP12-Governor-Pro`（`com.op12.governor`，`v4.0.0`）：本机 SQLite `LocalVaultDb`（26 表，WAL + FTS4）、`AesKeystoreVault`（AES-256-GCM + AndroidKeyStore）、`Op12AssetCatalog`、`Op12ChartsEngine`。
- **【注册机中控台】** `corepilot-`（`com.op12.keygen`，`v4.0`）：单控制台 `OWNER` 深水区、`ConsoleLocalDb`（25 表，WAL + FTS4）、`ConsoleKeystoreVault`、`ConsoleAssetCatalog`、`ConsoleChartsEngine`。
- **无服务器云端控制面**：Upstash REST 主通道 + CF Worker 代理 + Gitee/GitHub 策略与 OTA 镜像。本地历史、曲线、日志、资产全部落本机，禁止全量上报云端。

## 2. 接口契约与双轨策略
- **激活与绑定**：输入清洗（零宽字符/全角空格/回车/制表符）→ 本地 ECDSA 验签 → 立即放行进入主界面 → 异步 `claimCard` 竞速绑定（冲突自动回滚）。
- **守护校验**：首帧 `nowNetSec == 0L` 不误踢回门禁；有效网络时间戳就绪后校验过期、封禁与时钟回拨。
- **双轨轮询**：`DualTrackPollScheduler` 空闲退避 12–30s 止血，关键指令（激活/封禁/调时/公告/OTA）走前台快通道；命中 Upstash 立即取消镜像竞速并支持 `If-None-Match` / `304`。

## 3. 版本与真机兼容矩阵
| 维度 | 【主程序】 | 【注册机中控台】 |
|---|---|---|
| Android 编译目标 | JDK 17 / AGP Release（CI `#217` 绿灯） | JDK 17 / AGP Release（CI `#53` 绿灯） |
| 屏幕断点 | `<600dp` / `600–1024dp` / `>1024dp` | 同左 |
| 刷新率策略 | 120Hz 适配（8.3ms 帧预算），60fps 保底 | 同左 |
| 主题与字体 | 暗亮双主题，6 字重 `tabular-nums` | 同左 |

## 4. 灰度、强制更新与回滚 SOP
1. **OTA 灰度放量**：中控台配置 `otaRolloutPercent` 与 `whitelistMachines`，主程序通过 `isDeviceInOtaCanary()` 判定命中。
2. **故障回滚**：
   - 策略异常：主程序【策略中心】一键回滚历史版本或切换安全模式。
   - CI 异常：审计工作流 `Flagship Asset Audit and Build` 与正式签名工作流完全解耦，审计失败不会覆盖线上 Release APK。
   - 云端通道异常：`CloudCircuitRegistry` 自动熔断并切换备用镜像。

## 5. 发布检查单
- [ ] `python3 self_check_80.py` 全量静态检查 `FAIL=0`
- [ ] `python3 scripts/generate_flagship_assets.py` + `scripts/audit_assets_and_apk.py` 返回 `[AUDIT_PASS]`
- [ ] `python3 scripts/provision_fonts.py --module app` 核验 6 字重清单
- [ ] 双端正式签名工作流绿灯
- [ ] 双端 `Flagship Asset Audit and Build` 绿灯并留存 APK 分段体积日志
