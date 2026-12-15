package com.op12.governor

import android.os.Build
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class ProcLoad(
    val pid: String,
    val cpuPct: String,
    val name: String
)

data class CpuClusterInfo(
    val name: String,
    val label: String,
    val cpus: List<Int>,
    val availFreqsKhz: List<Long>,
    val availGovs: List<String>,
    val hwMinKhz: Long,
    val hwMaxKhz: Long,
    val curKhz: Long = 0L,
    val minKhz: Long = 0L,
    val maxKhz: Long = 0L,
    val gov: String = ""
)

data class GpuInfo(
    val supported: Boolean = false,
    val availFreqsHz: List<Long> = emptyList(),
    val availGovs: List<String> = emptyList(),
    val curHz: Long = 0L,
    val minHz: Long = 0L,
    val maxHz: Long = 0L,
    val gov: String = "",
    val busyPct: Int = 0
)

data class TelemetrySnapshot(
    val rootGranted: Boolean = false,
    val model: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
    val androidVer: String = Build.VERSION.RELEASE,
    val socModel: String = "",
    val gpuModel: String = "GPU",
    val topologyLabel: String = "",
    val selinux: String = "Enforcing",
    val kernelVer: String = "",
    val uptimeStr: String = "--",
    val tcpCc: String = "--",
    val daemons: List<String> = emptyList(),
    val safeMode: Boolean = false,
    val load1m: String = "0.00",
    val memPct: Int = 0,
    val memUsedMb: Int = 0,
    val memTotalMb: Int = 0,
    val swapUsedMb: Int = 0,
    val swapTotalMb: Int = 0,
    val cpuTempC: Float = 0f,
    val gpuTempC: Float = 0f,
    val battTempC: Float = 0f,
    val battMa: Int = 0,
    val battVoltV: Float = 0f,
    val battWatts: Float = 0f,
    val battCap: Int = 0,
    val battSoh: String = "",
    val totalCpuPct: Int = 0,
    val peakCpuPct: Int = 0,
    val peakCpuTempC: Float = 0f,
    val peakGpuTempC: Float = 0f,
    val peakWatts: Float = 0f,
    val activePreset: String = "自定义",
    val corePcts: Map<Int, Int> = emptyMap(),
    val clusters: List<CpuClusterInfo> = emptyList(),
    val gpu: GpuInfo = GpuInfo(),
    val topProcs: List<ProcLoad> = emptyList(),
    val rateLimitUs: String = "--",
    val uclampMinPct: String = "--",
    val ioReadAheadKb: String = "--"
)

object RootEngine {
    private const val STATE_DIR = "/data/adb/op12_governor_app"
    private const val BACKUP_FILE = "$STATE_DIR/stock_backup.env"
    private const val SAFE_FLAG = "$STATE_DIR/SAFE_MODE"

    private val CLUSTER_NAMES = listOf("能效小核", "性能中核 A", "性能中核 B", "超大核 Prime")

    private var cachedCpuTempPath: String? = null
    private var cachedGpuTempPath: String? = null
    private var cachedBattTempPath: String? = null
    private var cachedClusters: List<CpuClusterInfo> = emptyList()
    private var cachedGpuFreqs: List<Long> = emptyList()
    private var cachedGpuGovs: List<String> = emptyList()
    private var cachedGpuSupported: Boolean = false
    private var cachedModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
    private var cachedAndroid: String = Build.VERSION.RELEASE
    private var cachedSocModel: String = ""
    private var cachedGpuModel: String = "GPU"
    private var cachedTopologyLabel: String = ""
    private var cachedSelinux: String = "-"
    private var cachedKernelVer: String = ""
    private var cachedDaemons: List<String> = emptyList()
    private var cachedBattSoh: String = ""

    private var peakCpuPct: Int = 0
    private var peakCpuTempC: Float = 0f
    private var peakGpuTempC: Float = 0f
    private var peakWatts: Float = 0f
    private var activePreset: String = "原厂均衡"

    private val prevCpuStat = mutableMapOf<String, Pair<Long, Long>>()
    private val logs = ArrayDeque<String>(64)

    init {
        Shell.enableVerboseLogging = false
        Shell.setDefaultBuilder(
            Shell.Builder.create()
                .setFlags(Shell.FLAG_MOUNT_MASTER)
                .setTimeout(8)
        )
    }

    fun resetPeaks() {
        peakCpuPct = 0
        peakCpuTempC = 0f
        peakGpuTempC = 0f
        peakWatts = 0f
        log("已重置本轮峰值记录")
    }

    private fun log(msg: String) {
        val ts = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        synchronized(logs) {
            if (logs.size >= 60) logs.removeFirst()
            logs.addLast("[$ts] $msg")
        }
    }

    fun getLogsText(): String = synchronized(logs) {
        if (logs.isEmpty()) "暂无操作记录（在调频台修改参数后将记录于此）" else logs.joinToString("\n")
    }

    private fun runCmd(vararg cmds: String): List<String> {
        val res = Shell.cmd(*cmds).exec()
        return res.out
    }

    suspend fun discoverTopology(): TelemetrySnapshot = withContext(Dispatchers.IO) {
        val rootOk = Shell.getShell().isRoot
        if (!rootOk) {
            log("Root 权限未授予")
            return@withContext TelemetrySnapshot(rootGranted = false)
        }

        runCmd("mkdir -p $STATE_DIR")

        val metaOut = runCmd(
            "getprop ro.product.model",
            "getprop ro.build.version.release",
            "getenforce 2>/dev/null || echo unknown",
            "ps -A -o NAME 2>/dev/null | grep -E 'horae|oplus_perf|thermal' | sort -u | tr '\\n' ','",
            "cat /sys/class/oplus_chg/battery/battery_soh 2>/dev/null || echo ''",
            "uname -r 2>/dev/null || echo ''",
            "getprop ro.soc.model 2>/dev/null || getprop ro.board.platform 2>/dev/null || echo ''",
            "cat /sys/class/kgsl/kgsl-3d0/gpu_model 2>/dev/null || echo ''"
        )
        val rawModel = metaOut.getOrNull(0)?.trim().takeUnless { it.isNullOrEmpty() } ?: Build.MODEL
        cachedModel = if (rawModel.contains(Build.MANUFACTURER, ignoreCase = true)) rawModel else "${Build.MANUFACTURER} $rawModel".trim()
        cachedAndroid = metaOut.getOrNull(1)?.trim().takeUnless { it.isNullOrEmpty() } ?: Build.VERSION.RELEASE
        cachedSelinux = metaOut.getOrNull(2)?.trim().takeUnless { it.isNullOrEmpty() } ?: "-"
        cachedDaemons = metaOut.getOrNull(3)?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
        cachedBattSoh = metaOut.getOrNull(4)?.trim() ?: ""
        cachedKernelVer = metaOut.getOrNull(5)?.trim()?.substringBefore("-") ?: ""
        cachedSocModel = metaOut.getOrNull(6)?.trim().takeUnless { it.isNullOrEmpty() } ?: Build.HARDWARE
        cachedGpuModel = metaOut.getOrNull(7)?.trim().takeUnless { it.isNullOrEmpty() } ?: "GPU"

        val tzOut = runCmd(
            "for z in /sys/class/thermal/thermal_zone*; do " +
                "[ -r \"\$z/type\" ] && printf '%s|%s\\n' \"\$z/temp\" \"\$(cat \"\$z/type\" 2>/dev/null)\"; " +
            "done"
        )
        for (line in tzOut) {
            val parts = line.split("|", limit = 2)
            if (parts.size != 2) continue
            val path = parts[0].trim()
            val t = parts[1].trim().lowercase()
            if (cachedCpuTempPath == null && (t.contains("cpuss") || t.contains("cpu-0-0") || t.contains("soc"))) {
                cachedCpuTempPath = path
            } else if (cachedGpuTempPath == null && (t.contains("gpuss") || t.contains("kgsl"))) {
                cachedGpuTempPath = path
            } else if (cachedBattTempPath == null && (t.contains("batt") || t.contains("shell"))) {
                cachedBattTempPath = path
            }
        }

        val polOut = runCmd(
            "for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
                "[ -d \"\$p\" ] || continue; " +
                "printf '%s|%s|%s|%s|%s|%s\\n' " +
                "\"\$(basename \"\$p\")\" " +
                "\"\$(cat \"\$p/related_cpus\" 2>/dev/null)\" " +
                "\"\$(cat \"\$p/scaling_available_frequencies\" 2>/dev/null)\" " +
                "\"\$(cat \"\$p/scaling_available_governors\" 2>/dev/null)\" " +
                "\"\$(cat \"\$p/cpuinfo_min_freq\" 2>/dev/null)\" " +
                "\"\$(cat \"\$p/cpuinfo_max_freq\" 2>/dev/null)\"; " +
            "done"
        )
        val clusters = mutableListOf<CpuClusterInfo>()
        polOut.forEachIndexed { idx, line ->
            val p = line.split("|")
            if (p.size >= 6) {
                val pname = p[0].trim()
                val cpus = p[1].trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }
                val freqs = p[2].trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }.sorted()
                val govs = p[3].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                val hwMin = p[4].trim().toLongOrNull() ?: freqs.firstOrNull() ?: 0L
                val hwMax = p[5].trim().toLongOrNull() ?: freqs.lastOrNull() ?: 0L
                clusters.add(
                    CpuClusterInfo(
                        name = pname,
                        label = when {
                            polOut.size == 1 -> "全核集群"
                            idx == 0 -> "能效小核"
                            idx == polOut.lastIndex -> "超大核 Prime"
                            else -> "性能中核 ${'A' + (idx - 1)}"
                        },
                        cpus = cpus,
                        availFreqsKhz = freqs,
                        availGovs = govs,
                        hwMinKhz = hwMin,
                        hwMaxKhz = hwMax
                    )
                )
            }
        }
        cachedClusters = clusters
        cachedTopologyLabel = if (clusters.isNotEmpty()) {
            clusters.map { it.cpus.size }.reversed().joinToString("+") + " 物理架构"
        } else ""

        val gpuOut = runCmd(
            "if [ -d /sys/class/kgsl/kgsl-3d0/devfreq ]; then " +
                "printf '1|%s|%s\\n' " +
                "\"\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/available_frequencies 2>/dev/null)\" " +
                "\"\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/available_governors 2>/dev/null)\"; " +
            "else echo '0||'; fi"
        )
        val gp = gpuOut.firstOrNull()?.split("|") ?: emptyList()
        if (gp.firstOrNull() == "1") {
            cachedGpuSupported = true
            cachedGpuFreqs = gp.getOrNull(1)?.trim()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }?.sorted() ?: emptyList()
            cachedGpuGovs = gp.getOrNull(2)?.trim()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: emptyList()
        }

        ensureStockBackup()
        log("拓扑发现完成: ${clusters.size} 簇 CPU, 内核=${cachedKernelVer}, GPU=${cachedGpuSupported}")
        return@withContext pollTelemetryInternal()
    }

    suspend fun pollTelemetry(): TelemetrySnapshot = withContext(Dispatchers.IO) {
        if (!Shell.getShell().isRoot) return@withContext TelemetrySnapshot(rootGranted = false)
        return@withContext pollTelemetryInternal()
    }

    private fun pollTelemetryInternal(): TelemetrySnapshot {
        val cpuTPath = cachedCpuTempPath ?: "/dev/null"
        val gpuTPath = cachedGpuTempPath ?: "/dev/null"
        val battTPath = cachedBattTempPath ?: "/dev/null"

        val batch = buildString {
            append("[ -f $SAFE_FLAG ] && echo SAFE=1 || echo SAFE=0;")
            append("read l1 _ < /proc/loadavg 2>/dev/null; echo LOAD=\$l1;")
            append("read up _ < /proc/uptime 2>/dev/null; echo UP=\$up;")
            append("echo TCP=\$(cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null || echo '--');")
            append("grep -E '^(MemTotal|MemAvailable|SwapTotal|SwapFree):' /proc/meminfo 2>/dev/null | tr '\\n' ';'; echo '';")
            append("echo TEMPS=\$(cat $cpuTPath 2>/dev/null || echo 0),\$(cat $gpuTPath 2>/dev/null || echo 0),\$(cat $battTPath 2>/dev/null || echo 0);")
            append("echo BATT=\$(cat /sys/class/power_supply/battery/current_now 2>/dev/null || echo 0),\$(cat /sys/class/power_supply/battery/voltage_now 2>/dev/null || echo 0),\$(cat /sys/class/power_supply/battery/capacity 2>/dev/null || echo 0);")
            append("echo RL=\$(cat /sys/devices/system/cpu/cpufreq/policy0/uag/down_rate_limit_us /sys/devices/system/cpu/cpufreq/policy0/walt/down_rate_limit_us /sys/devices/system/cpu/cpufreq/policy0/schedutil/rate_limit_us 2>/dev/null | head -n 1);")
            append("echo UC=\$(cat /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null || echo '--');")
            append("echo IO=\$(cat /sys/block/sda/queue/read_ahead_kb 2>/dev/null || echo '--');")
            if (cachedGpuSupported) {
                append("echo GPU=\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/cur_freq 2>/dev/null || echo 0),\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/min_freq 2>/dev/null || echo 0),\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/max_freq 2>/dev/null || echo 0),\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null),\$(cat /sys/class/kgsl/kgsl-3d0/gpubusy 2>/dev/null);")
            }
            for (c in cachedClusters) {
                val p = "/sys/devices/system/cpu/cpufreq/${c.name}"
                append("echo POL=${c.name},\$(cat $p/scaling_cur_freq 2>/dev/null || echo 0),\$(cat $p/scaling_min_freq 2>/dev/null || echo 0),\$(cat $p/scaling_max_freq 2>/dev/null || echo 0),\$(cat $p/scaling_governor 2>/dev/null);")
            }
            append("ps -A -o PID,PCPU,NAME 2>/dev/null | sort -k2 -nr | head -n 5 | awk '{print \"PROC=\"\$1\"|\"\$2\"|\"\$3}';")
            append("head -n 10 /proc/stat 2>/dev/null")
        }

        val lines = runCmd(batch)
        var safeMode = false
        var load1m = "0.00"
        var uptimeStr = "--"
        var tcpCc = "--"
        var memPct = 0
        var memUsedMb = 0
        var memTotalMb = 0
        var swapUsedMb = 0
        var swapTotalMb = 0
        var cpuC = 0f
        var gpuC = 0f
        var battC = 0f
        var ma = 0
        var volts = 0f
        var watts = 0f
        var battCap = 0
        var rl = "--"
        var uc = "--"
        var ioRa = "--"
        var totalCpuPct = 0
        val corePcts = mutableMapOf<Int, Int>()
        val topProcs = mutableListOf<ProcLoad>()
        val updatedClusters = cachedClusters.associateBy { it.name }.toMutableMap()
        var gpuInfo = GpuInfo(supported = cachedGpuSupported, availFreqsHz = cachedGpuFreqs, availGovs = cachedGpuGovs)

        for (raw in lines) {
            when {
                raw.startsWith("SAFE=") -> safeMode = raw.substringAfter("SAFE=") == "1"
                raw.startsWith("LOAD=") -> load1m = raw.substringAfter("LOAD=").trim()
                raw.startsWith("UP=") -> {
                    val secs = raw.substringAfter("UP=").trim().toDoubleOrNull()?.toLong() ?: 0L
                    val h = secs / 3600L
                    val m = (secs % 3600L) / 60L
                    uptimeStr = "${h}h ${m}m"
                }
                raw.startsWith("TCP=") -> tcpCc = raw.substringAfter("TCP=").trim().ifEmpty { "--" }
                raw.contains("MemTotal:") -> {
                    val tot = Regex("MemTotal:\\s*(\\d+)").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val avail = Regex("MemAvailable:\\s*(\\d+)").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val swapT = Regex("SwapTotal:\\s*(\\d+)").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val swapF = Regex("SwapFree:\\s*(\\d+)").find(raw)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    if (tot > 0) {
                        memPct = (((tot - avail) * 100L) / tot).toInt().coerceIn(0, 100)
                        memTotalMb = (tot / 1024L).toInt()
                        memUsedMb = ((tot - avail) / 1024L).toInt()
                    }
                    if (swapT > 0) {
                        swapTotalMb = (swapT / 1024L).toInt()
                        swapUsedMb = ((swapT - swapF) / 1024L).toInt()
                    }
                }
                raw.startsWith("TEMPS=") -> {
                    val t = raw.substringAfter("TEMPS=").split(",")
                    cpuC = parseTempC(t.getOrNull(0))
                    gpuC = parseTempC(t.getOrNull(1))
                    battC = parseTempC(t.getOrNull(2))
                }
                raw.startsWith("BATT=") -> {
                    val b = raw.substringAfter("BATT=").split(",")
                    val rawC = b.getOrNull(0)?.trim()?.toLongOrNull() ?: 0L
                    val rawV = b.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L
                    battCap = b.getOrNull(2)?.trim()?.toIntOrNull() ?: 0
                    ma = if (abs(rawC) >= 20000L) (rawC / 1000L).toInt() else rawC.toInt()
                    volts = when {
                        rawV > 100000L -> rawV / 1_000_000f
                        rawV > 100L -> rawV / 1_000f
                        else -> 0f
                    }
                    watts = (abs(ma) / 1000f) * volts
                }
                raw.startsWith("RL=") -> rl = raw.substringAfter("RL=").trim().ifEmpty { "--" }
                raw.startsWith("UC=") -> uc = raw.substringAfter("UC=").trim().ifEmpty { "--" }
                raw.startsWith("IO=") -> ioRa = raw.substringAfter("IO=").trim().ifEmpty { "--" }
                raw.startsWith("PROC=") -> {
                    val p = raw.substringAfter("PROC=").split("|")
                    if (p.size >= 3 && p[0] != "PID" && p[2].isNotBlank()) {
                        topProcs.add(ProcLoad(pid = p[0], cpuPct = p[1], name = p[2]))
                    }
                }
                raw.startsWith("GPU=") -> {
                    val g = raw.substringAfter("GPU=").split(",")
                    val busyParts = g.getOrNull(4)?.trim()?.split(Regex("\\s+")) ?: emptyList()
                    val busyPct = if (busyParts.size == 2) {
                        val b0 = busyParts[0].toLongOrNull() ?: 0L
                        val b1 = busyParts[1].toLongOrNull() ?: 0L
                        if (b1 > 0) ((b0 * 100L) / b1).toInt().coerceIn(0, 100) else 0
                    } else 0
                    gpuInfo = gpuInfo.copy(
                        curHz = g.getOrNull(0)?.trim()?.toLongOrNull() ?: 0L,
                        minHz = g.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L,
                        maxHz = g.getOrNull(2)?.trim()?.toLongOrNull() ?: 0L,
                        gov = g.getOrNull(3)?.trim() ?: "",
                        busyPct = busyPct
                    )
                }
                raw.startsWith("POL=") -> {
                    val p = raw.substringAfter("POL=").split(",")
                    val name = p.getOrNull(0) ?: continue
                    val old = updatedClusters[name] ?: continue
                    updatedClusters[name] = old.copy(
                        curKhz = p.getOrNull(1)?.trim()?.toLongOrNull() ?: 0L,
                        minKhz = p.getOrNull(2)?.trim()?.toLongOrNull() ?: 0L,
                        maxKhz = p.getOrNull(3)?.trim()?.toLongOrNull() ?: 0L,
                        gov = p.getOrNull(4)?.trim() ?: ""
                    )
                }
                raw.startsWith("cpu") -> {
                    val parts = raw.trim().split(Regex("\\s+"))
                    if (parts.size >= 5) {
                        val cname = parts[0]
                        val nums = parts.drop(1).mapNotNull { it.toLongOrNull() }
                        val idle = nums.getOrElse(3) { 0L } + nums.getOrElse(4) { 0L }
                        val tot = nums.sum()
                        val prev = prevCpuStat[cname]
                        val pct = if (prev != null && tot > prev.first) {
                            val dt = tot - prev.first
                            val di = idle - prev.second
                            (((dt - di).toFloat() / dt.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                        } else 0
                        prevCpuStat[cname] = tot to idle
                        if (cname == "cpu") totalCpuPct = pct
                        else cname.removePrefix("cpu").toIntOrNull()?.let { corePcts[it] = pct }
                    }
                }
            }
        }

        peakCpuPct = max(peakCpuPct, totalCpuPct)
        if (cpuC in 1f..125f) peakCpuTempC = max(peakCpuTempC, cpuC)
        if (gpuC in 1f..125f) peakGpuTempC = max(peakGpuTempC, gpuC)
        if (watts in 0.1f..120f) peakWatts = max(peakWatts, watts)

        return TelemetrySnapshot(
            rootGranted = true,
            model = cachedModel,
            androidVer = cachedAndroid,
            socModel = cachedSocModel,
            gpuModel = cachedGpuModel,
            topologyLabel = cachedTopologyLabel,
            selinux = cachedSelinux,
            kernelVer = cachedKernelVer,
            uptimeStr = uptimeStr,
            tcpCc = tcpCc,
            daemons = cachedDaemons,
            safeMode = safeMode,
            load1m = load1m,
            memPct = memPct,
            memUsedMb = memUsedMb,
            memTotalMb = memTotalMb,
            swapUsedMb = swapUsedMb,
            swapTotalMb = swapTotalMb,
            cpuTempC = cpuC,
            gpuTempC = gpuC,
            battTempC = battC,
            battMa = ma,
            battVoltV = volts,
            battWatts = watts,
            battCap = battCap,
            battSoh = cachedBattSoh,
            totalCpuPct = totalCpuPct,
            peakCpuPct = peakCpuPct,
            peakCpuTempC = peakCpuTempC,
            peakGpuTempC = peakGpuTempC,
            peakWatts = peakWatts,
            activePreset = activePreset,
            corePcts = corePcts,
            clusters = cachedClusters.mapNotNull { updatedClusters[it.name] },
            gpu = gpuInfo,
            topProcs = topProcs,
            rateLimitUs = rl,
            uclampMinPct = uc,
            ioReadAheadKb = ioRa
        )
    }

    private fun parseTempC(s: String?): Float {
        val v = s?.trim()?.toFloatOrNull() ?: 0f
        return if (v > 1000f) v / 1000f else v
    }

    private fun ensureStockBackup() {
        runCmd(
            "if [ ! -f $BACKUP_FILE ]; then " +
                ": > $BACKUP_FILE; " +
                "for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
                    "[ -d \"\$p\" ] || continue; pn=\$(basename \"\$p\"); " +
                    "printf '%s_min=%s\\n%s_max=%s\\n%s_gov=%s\\n' \"\$pn\" \"\$(cat \"\$p/scaling_min_freq\")\" \"\$pn\" \"\$(cat \"\$p/scaling_max_freq\")\" \"\$pn\" \"\$(cat \"\$p/scaling_governor\")\" >> $BACKUP_FILE; " +
                "done; " +
                "if [ -d /sys/class/kgsl/kgsl-3d0/devfreq ]; then " +
                    "printf 'gpu_min=%s\\ngpu_max=%s\\ngpu_gov=%s\\n' \"\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/min_freq)\" \"\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/max_freq)\" \"\$(cat /sys/class/kgsl/kgsl-3d0/devfreq/governor)\" >> $BACKUP_FILE; " +
                "fi; " +
                "printf 'uclamp=%s\\nio_ra=%s\\n' \"\$(cat /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null)\" \"\$(cat /sys/block/sda/queue/read_ahead_kb 2>/dev/null)\" >> $BACKUP_FILE; " +
            "fi"
        )
    }

    suspend fun applyCpuCluster(policy: String, minKhz: Long, maxKhz: Long, gov: String): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        activePreset = "自定义"
        val p = "/sys/devices/system/cpu/cpufreq/$policy"
        val res = Shell.cmd(
            "cur_max=\$(cat $p/scaling_max_freq 2>/dev/null || echo 0); " +
            "if [ $minKhz -gt \$cur_max ]; then " +
                "printf '%s' $maxKhz > $p/scaling_max_freq && printf '%s' $minKhz > $p/scaling_min_freq; " +
            "else " +
                "printf '%s' $minKhz > $p/scaling_min_freq && printf '%s' $maxKhz > $p/scaling_max_freq; " +
            "fi; " +
            "printf '%s' '$gov' > $p/scaling_governor"
        ).exec()
        val msg = if (res.isSuccess) "$policy 已应用 (${minKhz / 1000}-${maxKhz / 1000} MHz · $gov)" else "写入失败"
        log(msg)
        msg
    }

    suspend fun applyGpu(minHz: Long, maxHz: Long, gov: String): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        activePreset = "自定义"
        val desc = cachedGpuFreqs.sortedDescending()
        val pMin = desc.indexOf(minHz).takeIf { it >= 0 }
        val pMax = desc.indexOf(maxHz).takeIf { it >= 0 }
        val kgsl = "/sys/class/kgsl/kgsl-3d0"
        val cmds = mutableListOf(
            "cur_max=\$(cat $kgsl/devfreq/max_freq 2>/dev/null || echo 0); " +
            "if [ $minHz -gt \$cur_max ]; then " +
                "printf '%s' $maxHz > $kgsl/devfreq/max_freq && printf '%s' $minHz > $kgsl/devfreq/min_freq; " +
            "else " +
                "printf '%s' $minHz > $kgsl/devfreq/min_freq && printf '%s' $maxHz > $kgsl/devfreq/max_freq; " +
            "fi",
            "printf '%s' '$gov' > $kgsl/devfreq/governor 2>/dev/null || true",
            "[ -w /sys/kernel/gpu/gpu_min_clock ] && printf '%s' ${minHz / 1_000_000L} > /sys/kernel/gpu/gpu_min_clock 2>/dev/null || true",
            "[ -w /sys/kernel/gpu/gpu_max_clock ] && printf '%s' ${maxHz / 1_000_000L} > /sys/kernel/gpu/gpu_max_clock 2>/dev/null || true"
        )
        if (pMax != null) cmds.add("[ -w $kgsl/max_pwrlevel ] && printf '%s' $pMax > $kgsl/max_pwrlevel 2>/dev/null || true")
        if (pMin != null) cmds.add("[ -w $kgsl/min_pwrlevel ] && printf '%s' $pMin > $kgsl/min_pwrlevel 2>/dev/null || true")
        val res = Shell.cmd(*cmds.toTypedArray()).exec()
        val msg = if (res.isSuccess) "GPU 三通道已写入 (${minHz / 1_000_000}-${maxHz / 1_000_000} MHz · $gov)" else "GPU 写入失败"
        log(msg)
        msg
    }

    suspend fun applyPreset(mode: String): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        for (c in cachedClusters) {
            if (c.availFreqsKhz.isEmpty()) continue
            val fMin = c.availFreqsKhz.first()
            val fMid = c.availFreqsKhz[(c.availFreqsKhz.size * 0.45f).toInt().coerceIn(0, c.availFreqsKhz.lastIndex)]
            val fEco = c.availFreqsKhz[(c.availFreqsKhz.size * 0.65f).toInt().coerceIn(0, c.availFreqsKhz.lastIndex)]
            val fMax = c.availFreqsKhz.last()
            val defGov = when {
                "uag" in c.availGovs -> "uag"
                "walt" in c.availGovs -> "walt"
                else -> c.availGovs.firstOrNull() ?: "schedutil"
            }
            when (mode) {
                "eco" -> applyCpuCluster(c.name, fMin, fEco, defGov)
                "balance" -> applyCpuCluster(c.name, fMin, fMax, defGov)
                "performance" -> applyCpuCluster(c.name, fMid, fMax, defGov)
                "lock_max" -> {
                    val pGov = if ("performance" in c.availGovs) "performance" else defGov
                    applyCpuCluster(c.name, fMax, fMax, pGov)
                }
            }
        }
        if (cachedGpuSupported && cachedGpuFreqs.isNotEmpty()) {
            val gMin = cachedGpuFreqs.first()
            val gMid = cachedGpuFreqs[(cachedGpuFreqs.size * 0.45f).toInt().coerceIn(0, cachedGpuFreqs.lastIndex)]
            val gEco = cachedGpuFreqs[(cachedGpuFreqs.size * 0.65f).toInt().coerceIn(0, cachedGpuFreqs.lastIndex)]
            val gMax = cachedGpuFreqs.last()
            val gDefGov = cachedGpuGovs.firstOrNull { it.contains("adreno") } ?: cachedGpuGovs.firstOrNull() ?: "msm-adreno-tz"
            when (mode) {
                "eco" -> applyGpu(gMin, gEco, gDefGov)
                "balance" -> applyGpu(gMin, gMax, gDefGov)
                "performance" -> applyGpu(gMid, gMax, gDefGov)
                "lock_max" -> applyGpu(gMax, gMax, if ("performance" in cachedGpuGovs) "performance" else gDefGov)
            }
        }
        when (mode) {
            "eco" -> {
                setRateLimitUs(4000); setUclampMin(0); setIoReadAhead(128)
                activePreset = "极客省电"
            }
            "balance" -> {
                setRateLimitUs(1000); setUclampMin(0); setIoReadAhead(512)
                activePreset = "日常均衡"
            }
            "performance" -> {
                setRateLimitUs(500); setUclampMin(25); setIoReadAhead(1024)
                activePreset = "性能释放"
            }
            "lock_max" -> {
                setRateLimitUs(500); setUclampMin(45); setIoReadAhead(1024)
                activePreset = "全核锁满"
            }
        }
        log("全栈场景预设已切换: $activePreset")
        "全栈预设「$activePreset」已生效"
    }

    suspend fun setRateLimitUs(us: Int): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        Shell.cmd(
            "for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
                "for n in \"\$p/uag/down_rate_limit_us\" \"\$p/uag/up_rate_limit_us\" \"\$p/uag/rate_limit_us\" \"\$p/walt/down_rate_limit_us\" \"\$p/schedutil/rate_limit_us\"; do " +
                    "[ -w \"\$n\" ] && printf '%s' $us > \"\$n\" 2>/dev/null || true; " +
                "done; " +
            "done"
        ).exec()
        log("响应延迟已设为 ${us}µs")
        "响应延迟已设为 ${us}µs"
    }

    suspend fun setUclampMin(pct: Int): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        Shell.cmd("printf '%s' $pct > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null").exec()
        log("前台 Uclamp 已设为 $pct%")
        "前台算力保底已设为 $pct%"
    }

    suspend fun setIoReadAhead(kb: Int): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        Shell.cmd("printf '%s' $kb > /sys/block/sda/queue/read_ahead_kb 2>/dev/null").exec()
        log("UFS 闪存预读已设为 $kb KB")
        "闪存预读已设为 $kb KB"
    }

    suspend fun setTcpCongestion(algo: String): String = withContext(Dispatchers.IO) {
        if (isSafeModeActive()) return@withContext "安全模式已锁定写入"
        val res = Shell.cmd("printf '%s' '$algo' > /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null").exec()
        val msg = if (res.isSuccess) "TCP 拥塞算法已切为 $algo" else "内核不支持 $algo"
        log(msg)
        msg
    }

    suspend fun setSafeMode(enable: Boolean): String = withContext(Dispatchers.IO) {
        if (enable) {
            restoreStock()
            Shell.cmd("touch $SAFE_FLAG").exec()
            activePreset = "安全模式"
            log("安全模式已开启（已还原出厂并锁定写入）")
            "安全模式已开启"
        } else {
            Shell.cmd("rm -f $SAFE_FLAG").exec()
            activePreset = "原厂均衡"
            log("安全模式已关闭")
            "安全模式已关闭"
        }
    }

    suspend fun restoreStock(): String = withContext(Dispatchers.IO) {
        Shell.cmd(
            "rm -f $SAFE_FLAG; " +
            "if [ -f $BACKUP_FILE ]; then " +
                ". $BACKUP_FILE; " +
                "for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
                    "pn=\$(basename \"\$p\"); " +
                    "eval \"bmin=\\\${\${pn}_min:-}\"; eval \"bmax=\\\${\${pn}_max:-}\"; eval \"bgov=\\\${\${pn}_gov:-}\"; " +
                    "[ -n \"\$bmin\" ] && printf '%s' \"\$bmin\" > \"\$p/scaling_min_freq\" 2>/dev/null || true; " +
                    "[ -n \"\$bmax\" ] && printf '%s' \"\$bmax\" > \"\$p/scaling_max_freq\" 2>/dev/null || true; " +
                    "[ -n \"\$bgov\" ] && printf '%s' \"\$bgov\" > \"\$p/scaling_governor\" 2>/dev/null || true; " +
                "done; " +
                "[ -n \"\${gpu_min:-}\" ] && printf '%s' \"\$gpu_min\" > /sys/class/kgsl/kgsl-3d0/devfreq/min_freq 2>/dev/null || true; " +
                "[ -n \"\${gpu_max:-}\" ] && printf '%s' \"\$gpu_max\" > /sys/class/kgsl/kgsl-3d0/devfreq/max_freq 2>/dev/null || true; " +
                "[ -n \"\${gpu_gov:-}\" ] && printf '%s' \"\$gpu_gov\" > /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null || true; " +
                "[ -n \"\${uclamp:-}\" ] && printf '%s' \"\$uclamp\" > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null || true; " +
                "[ -n \"\${io_ra:-}\" ] && printf '%s' \"\$io_ra\" > /sys/block/sda/queue/read_ahead_kb 2>/dev/null || true; " +
            "fi"
        ).exec()
        activePreset = "原厂均衡"
        log("已恢复出厂默认设置")
        "已恢复出厂默认设置"
    }

    private fun isSafeModeActive(): Boolean = Shell.cmd("[ -f $SAFE_FLAG ] && echo 1 || echo 0").exec().out.firstOrNull() == "1"
}
