package com.jchuang1977.numbertrail.ui.common

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import com.jchuang1977.numbertrail.R
import com.jchuang1977.numbertrail.domain.model.BoardThemeId
import com.jchuang1977.numbertrail.domain.model.DailyDayRecord
import com.jchuang1977.numbertrail.domain.model.DailyStageTier
import com.jchuang1977.numbertrail.domain.model.LadderRank
import com.jchuang1977.numbertrail.domain.model.UserProgress

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return "%d:%02d".format(m, s)
}

@StringRes
fun DailyStageTier.titleRes(): Int = when (this) {
    DailyStageTier.WARMUP_5 -> R.string.stage_warmup
    DailyStageTier.FLOW_6 -> R.string.stage_flow
    DailyStageTier.WARP_7 -> R.string.stage_warp
    DailyStageTier.MASTER_8 -> R.string.stage_master
}

@StringRes
fun LadderRank.titleRes(): Int = when (this) {
    LadderRank.BRONZE_APPRENTICE -> R.string.rank_bronze
    LadderRank.SILVER_WALKER -> R.string.rank_silver
    LadderRank.JADE_ARCHITECT -> R.string.rank_jade
    LadderRank.AMBER_NAVIGATOR -> R.string.rank_amber
    LadderRank.CELESTIAL_MASTER -> R.string.rank_celestial
    LadderRank.ENDLESS_LEGEND -> R.string.rank_legend
}

@StringRes
fun BoardThemeId.titleRes(): Int = when (this) {
    BoardThemeId.DEFAULT -> R.string.board_theme_default
    BoardThemeId.BLUEPRINT -> R.string.board_theme_blueprint
    BoardThemeId.TERRACOTTA -> R.string.board_theme_terracotta
    BoardThemeId.AURORA -> R.string.board_theme_aurora
}

fun buildDailyShareText(
    context: Context,
    dateIso: String,
    dayRecord: DailyDayRecord?,
    progress: UserProgress
): String {
    val crown = if (dayRecord?.isFullClear == true) " 👑" else ""
    val appTitle = context.getString(R.string.app_name)
    val lines = buildList {
        add("$appTitle #$dateIso$crown")
        val row1 = buildStageSummary(dayRecord, 0, "5×5") + "  |  " + buildStageSummary(dayRecord, 1, "6×6")
        val row2 = buildStageSummary(dayRecord, 2, "7×7") + "  |  " + buildStageSummary(dayRecord, 3, "8×8")
        add(row1)
        add(row2)
        val rankLabel = context.getString(progress.rank.titleRes())
        add("🔥 ${progress.currentStreak}d Streak · $rankLabel (${progress.ladderLp} LP)")
    }
    return lines.joinToString("\n")
}

private fun buildStageSummary(record: DailyDayRecord?, index: Int, sizeLabel: String): String {
    val stage = record?.stages?.get(index)
    return if (stage != null && stage.completed) {
        val mark = if (stage.hintsUsed == 0) "🟩" else "🟨"
        "$sizeLabel $mark ${formatDuration(stage.elapsedSeconds)}"
    } else {
        "$sizeLabel ⬜ --:--"
    }
}

fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, null))
}
