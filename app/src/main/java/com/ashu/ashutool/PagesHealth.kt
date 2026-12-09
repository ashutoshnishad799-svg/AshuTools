/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * How worn the battery and the storage are.
 * Battery health is estimated from the battery's current full-charge capacity
 * compared with its original design capacity, when those capacity files are available.
 * Storage life comes from the UFS or eMMC health report, which the flash chip keeps
 * itself, in steps of ten percent. The storage report and some battery files need root.
 */
object Health {
    class Rep(
        val root: Boolean,
        val batPct: Int?,
        val batSource: String,
        val cycles: Int?,
        val fullMah: Int?,
        val designMah: Int?,
        val batText: String,
        val tempC: Float,
        val mv: Int,
        val storage: String,
        val model: String,
        val lifeA: Int?,
        val lifeB: Int?,
        val eol: String,
        val totalGb: Float,
        val freeGb: Float,
        val ramMb: Long
    ) {
        /** Share of the storage life that is left, as a range. Null when the phone does not report it. */
        val storageLeft: Pair<Int, Int>?
            get() {
                val n = listOfNotNull(lifeA, lifeB)
                    .filter { it in 1..11 }
                    .maxOrNull() ?: return null

                return if (n >= 11) {
                    Pair(0, 0)
                } else {
                    Pair(100 - n * 10, 100 - (n - 1) * 10)
                }
            }

        val storageMid: Int?
            get() = storageLeft?.let { (it.first + it.second) / 2 }

        /** The average of the health numbers that this phone gives. */
        val overall: Int?
            get() {
                val values = listOfNotNull(batPct, storageMid)
                return if (values.isEmpty()) null else values.sum() / values.size
            }
    }

    private fun num(s: String?): Int? {
        val t = s?.trim()?.split(" ", "\t")
            ?.firstOrNull { it.isNotEmpty() } ?: return null

        return try {
            if (t.startsWith("0x") || t.startsWith("0X")) {
                t.substring(2).toInt(16)
            } else {
                t.toInt()
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun second(s: String?): Int? {
        val p = s?.trim()?.split(" ", "\t")
            ?.filter { it.isNotEmpty() } ?: return null

        return if (p.size >= 2) num(p[1]) else null
    }

    /** Capacity files give microamp hours on most phones and milliamp hours on some. */
    private fun mah(raw: Int?): Int? =
        if (raw == null || raw <= 0) {
            null
        } else if (raw < 20000) {
            raw
        } else {
            raw / 1000
        }

    private fun eolText(v: Int?): String = when (v) {
        1 -> "Normal"
        2 -> "Warning: about 80% of the spare blocks are used"
        3 -> "Critical: the spare blocks are almost used up"
        else -> ""
    }

    /** Reads everything. Blocking, call it off the main thread. */
    fun read(ctx: Context): Rep {
        val kv = HashMap<String, String>()
        val root = Root.isGranted()

        if (root) {
            val cmd = listOf(
                "echo b_full=\$(cat /sys/class/power_supply/battery/charge_full 2>/dev/null)",
                "echo b_design=\$(cat /sys/class/power_supply/battery/charge_full_design 2>/dev/null)",
                "echo b_cycles=\$(cat /sys/class/power_supply/battery/cycle_count 2>/dev/null)",
                "echo c_full=\$(cat /sys/class/power_supply/bms/charge_full 2>/dev/null)",
                "echo c_design=\$(cat /sys/class/power_supply/bms/charge_full_design 2>/dev/null)",
                "echo c_cycles=\$(cat /sys/class/power_supply/bms/cycle_count 2>/dev/null)",
                "H=\$(find /sys/devices -maxdepth 6 -type d -name health_descriptor 2>/dev/null | head -n 1)",
                "echo u_dir=\$H",
                "echo u_a=\$(cat \$H/life_time_estimation_a 2>/dev/null)",
                "echo u_b=\$(cat \$H/life_time_estimation_b 2>/dev/null)",
                "echo u_eol=\$(cat \$H/eol_info 2>/dev/null)",
                "M=\$(ls -d /sys/class/mmc_host/mmc0/mmc0:* 2>/dev/null | head -n 1)",
                "echo e_life=\$(cat \$M/life_time 2>/dev/null)",
                "echo e_eol=\$(cat \$M/pre_eol_info 2>/dev/null)",
                "echo model=\$(cat /sys/block/sda/device/model 2>/dev/null)",
                "echo vendor=\$(cat /sys/block/sda/device/vendor 2>/dev/null)"
            ).joinToString("; ")

            for (line in Root.run(cmd)) {
                val i = line.indexOf('=')
                if (i > 0) {
                    kv[line.substring(0, i)] = line.substring(i + 1).trim()
                }
            }
        }

        // Battery
        val sticky: Intent? =
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        val bm = ctx.getSystemService(BatteryManager::class.java)
        val full = mah(num(kv["b_full"]) ?: num(kv["c_full"]))
        val design = mah(num(kv["b_design"]) ?: num(kv["c_design"]))

        var pct: Int? = null
        var src = ""

        // Estimate battery health from current full-charge capacity
        // compared with the original design capacity.
        if (full != null && design != null && design > 0) {
            pct = (full * 100 / design).coerceIn(1, 100)
            src = "Estimated from full/design capacity"
        }

        var cycles: Int? = null
        val cc = sticky?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1

        if (cc >= 0) cycles = cc
        if (cycles == null) {
            cycles = num(kv["b_cycles"]) ?: num(kv["c_cycles"])
        }

        val hl = sticky?.getIntExtra(
            BatteryManager.EXTRA_HEALTH,
            BatteryManager.BATTERY_HEALTH_UNKNOWN
        ) ?: BatteryManager.BATTERY_HEALTH_UNKNOWN

        val batText = when (hl) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Not reported"
        }

        val temp = (
            sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        ) / 10f

        var mv = sticky?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        if (mv in 1..99) mv *= 1000

        // Storage
        var a: Int? = null
        var b: Int? = null
        var eol = ""
        var kind = "Flash storage"

        if (!kv["u_dir"].isNullOrEmpty()) {
            kind = "UFS"
            a = num(kv["u_a"])
            b = num(kv["u_b"])
            eol = eolText(num(kv["u_eol"]))
        } else if (!kv["e_life"].isNullOrEmpty()) {
            kind = "eMMC"
            a = num(kv["e_life"])
            b = second(kv["e_life"])
            eol = eolText(num(kv["e_eol"]))
        }

        val model = listOf(
            kv["vendor"] ?: "",
            kv["model"] ?: ""
        ).filter { it.isNotEmpty() }.joinToString(" ")

        val st = try {
            StatFs(Environment.getDataDirectory().path)
        } catch (e: Exception) {
            null
        }

        val total = if (st != null) st.totalBytes / 1073741824f else 0f
        val free = if (st != null) st.availableBytes / 1073741824f else 0f

        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)

        return Rep(
            root,
            pct,
            src,
            cycles,
            full,
            design,
            batText,
            temp,
            mv,
            kind,
            model,
            a,
            b,
            eol,
            total,
            free,
            mi.totalMem / 1048576L
        )
    }

    fun text(r: Rep): String {
        val sb = StringBuilder("Device health\n")

        r.overall?.let { sb.append("Overall: $it%\n") }

        sb.append("Battery: ")
            .append(r.batPct?.let { "$it%" } ?: "not reported")
            .append(" (")
            .append(r.batText)
            .append(")\n")

        r.cycles?.let { sb.append("Cycles: $it\n") }

        if (r.fullMah != null && r.designMah != null) {
            sb.append("Capacity: ${r.fullMah} of ${r.designMah} mAh\n")
        }

        sb.append("Storage: ${r.storage}")
            .append(if (r.model.isNotEmpty()) " ${r.model}" else "")
            .append("\n")

        r.storageLeft?.let {
            sb.append("Storage life left: ${it.first} to ${it.second}%\n")
        }

        if (r.eol.isNotEmpty()) {
            sb.append("Storage status: ${r.eol}\n")
        }

        sb.append("Free space: ${"%.1f".format(r.freeGb)} of ${"%.1f".format(r.totalGb)} GB\n")
        sb.append("RAM: ${"%.1f".format(r.ramMb / 1024f)} GB")

        return sb.toString()
    }
}

private fun healthGrad(p: Int): Grad =
    if (p >= 80) GGreen else if (p >= 50) GFire else GRed

@Composable
fun HealthPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var rep by remember { mutableStateOf<Health.Rep?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun load() {
        scope.launch {
            busy = true
            rep = withContext(Dispatchers.IO) { Health.read(ctx) }
            busy = false
        }
    }

    LaunchedEffect(Unit) { load() }

    Page(
        "Device health",
        "How worn your battery and storage are",
        GTeal,
        Icons.Outlined.HealthAndSafety,
        action = {
            CircleBtn(Icons.Outlined.Refresh, "Refresh") {
                if (!busy) load()
            }
        }
    ) {
        val r = rep

        if (r == null) {
            item {
                Glass {
                    Hint("Reading the phone")
                }
            }
        } else {
            r.overall?.let { o ->
                item {
                    Glass {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Gauge(
                                o / 100f,
                                "$o%",
                                "Overall",
                                Icons.Outlined.HealthAndSafety,
                                healthGrad(o),
                                dia = 112.dp
                            )

                            Spacer(Modifier.width(18.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (o >= 80) "In good shape"
                                    else if (o >= 50) "Showing some wear"
                                    else "Worn",
                                    color = TextHi,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    "The average of the health numbers this phone reports: the battery and the storage.",
                                    color = TextLo,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            item {
                Glass {
                    SectionTitle("Battery", r.batText)

                    val bp = r.batPct

                    if (bp != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Gauge(
                                bp / 100f,
                                "$bp%",
                                "Health",
                                Icons.Outlined.BatteryFull,
                                healthGrad(bp),
                                dia = 96.dp
                            )

                            Spacer(Modifier.width(16.dp))

                            Text(
                                "What the battery holds now, compared with when it was new.",
                                color = TextLo,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                    } else {
                        Hint("This phone does not report a battery health number.")
                    }

                    InfoRow("Cycles", r.cycles?.toString() ?: "Not reported")

                    if (r.fullMah != null && r.designMah != null) {
                        InfoRow("Capacity", "${r.fullMah} of ${r.designMah} mAh")
                    } else if (r.designMah != null) {
                        InfoRow("Capacity", "${r.designMah} mAh when new")
                    }

                    InfoRow("Temperature", "${"%.1f".format(r.tempC)}\u00B0C")

                    if (r.mv > 0) {
                        InfoRow("Voltage", "${"%.2f".format(r.mv / 1000f)} V")
                    }

                    if (r.batSource.isNotEmpty()) {
                        InfoRow("Source", r.batSource)
                    }
                }
            }

            item {
                Glass {
                    SectionTitle(
                        "Storage",
                        if (r.model.isNotEmpty()) "${r.storage}, ${r.model}" else r.storage
                    )

                    val left = r.storageLeft
                    val mid = r.storageMid

                    if (left != null && mid != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Gauge(
                                mid / 100f,
                                "$mid%",
                                "Life left",
                                Icons.Outlined.SdStorage,
                                healthGrad(mid),
                                dia = 96.dp
                            )

                            Spacer(Modifier.width(16.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${left.first} to ${left.second}% left",
                                    color = TextHi,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Text(
                                    "The flash chip counts its own wear, in steps of ten percent.",
                                    color = TextLo,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        r.lifeA?.let {
                            InfoRow(
                                "Wear, type A",
                                if (it in 1..10) {
                                    "${(it - 1) * 10} to ${it * 10}% used"
                                } else if (it == 11) {
                                    "Beyond its life"
                                } else {
                                    "Not reported"
                                }
                            )
                        }

                        r.lifeB?.let {
                            InfoRow(
                                "Wear, type B",
                                if (it in 1..10) {
                                    "${(it - 1) * 10} to ${it * 10}% used"
                                } else if (it == 11) {
                                    "Beyond its life"
                                } else {
                                    "Not reported"
                                }
                            )
                        }

                        if (r.eol.isNotEmpty()) {
                            InfoRow("Status", r.eol)
                        }
                    } else {
                        Hint(
                            if (r.root) {
                                "This phone does not report the life of its storage."
                            } else {
                                "Storage life needs root."
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    if (r.totalGb > 0f) {
                        Bar(
                            (r.totalGb - r.freeGb) / r.totalGb,
                            if (r.freeGb / r.totalGb < 0.1f) GRed else GTeal
                        )

                        Spacer(Modifier.height(6.dp))

                        InfoRow(
                            "Space",
                            "${"%.1f".format(r.freeGb)} GB free of ${"%.1f".format(r.totalGb)} GB"
                        )
                    }
                }
            }

            item {
                Glass {
                    SectionTitle("Memory")
                    InfoRow("RAM", "${"%.1f".format(r.ramMb / 1024f)} GB")
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassButton(Icons.Outlined.ContentCopy, "Copy report") {
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(
                            ClipData.newPlainText("Device health", Health.text(r))
                        )
                        toast(ctx, "Report copied")
                    }

                    GlassButton(
                        Icons.Outlined.Refresh,
                        if (busy) "Reading" else "Read again"
                    ) {
                        if (!busy) load()
                    }
                }
            }
        }
    }
}