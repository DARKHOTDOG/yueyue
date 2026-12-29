package com.yueyue.calendar

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.TreeSet

/** 一段经期：从 start 到 end 的连续几天。日历上前后分开的两组粉色日期，就是两段经期。 */
data class Episode(val start: LocalDate, val end: LocalDate)

/** 预测的下次经期：从 start 开始，到 endExclusive 的前一天结束。 */
data class Prediction(val start: LocalDate, val endExclusive: LocalDate) {
    fun contains(day: LocalDate): Boolean = !day.isBefore(start) && day.isBefore(endExclusive)
}

/**
 * 经期记录的保管处：负责保存、读取、记录和取消，以及计算预测。
 * 所有数据只存在这个 App 自己的私有空间里，不联网。
 */
class PeriodStore(context: Context) {

    /** 所有被标记为经期的日期，自动按先后顺序排列。 */
    private val days: TreeSet<LocalDate> = TreeSet()

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        // 启动时把上次保存的日期读出来
        prefs.getStringSet(KEY_DATES, emptySet())?.forEach { text ->
            runCatching { LocalDate.parse(text) }.getOrNull()?.let { days.add(it) }
        }
    }

    /** 这一天是不是经期 */
    fun isPeriodDay(day: LocalDate): Boolean = days.contains(day)

    /** 点一下日期：如果还不是经期就记上，如果已经是经期就取消。返回现在是不是经期。 */
    fun toggle(day: LocalDate): Boolean {
        val isPeriodNow = if (days.remove(day)) {
            false
        } else {
            days.add(day)
            true
        }
        save()
        return isPeriodNow
    }

    /**
     * 把粉色日期归成一段段经期。
     * 两段粉色日期中间如果只断开 1 到 2 天，仍然算作同一次经期，
     * 这样漏点一两天不会把一次经期拆成两次、拉偏预测。
     */
    fun episodes(): List<Episode> {
        val result = ArrayList<Episode>()
        for (day in days) {
            val last = result.lastOrNull()
            if (last != null && !day.isAfter(last.end.plusDays(MAX_GAP_DAYS + 1L))) {
                // 和上一段之间断开不超过 2 天，并入上一段
                result[result.size - 1] = Episode(last.start, day)
            } else {
                result.add(Episode(day, day))
            }
        }
        return result
    }

    /**
     * 预测下次经期，用的是「日历平均法」。
     * 规则：至少要有两段经期才预测，只用最近 6 段经期的数据。
     * 开始日 = 最近一段经期的第一天 + 这几段经期之间的平均间隔。
     * 持续天数 = 这几段经期的平均天数。
     * 如果按这个算出来的日期已经整个过去了，就往后顺延一个周期，直到落在今天或以后。
     */
    fun prediction(): Prediction? {
        val list = episodes().takeLast(MAX_TRACKED_EPISODES)
        if (list.size < 2) return null

        var totalGap = 0L
        for (i in 1 until list.size) {
            totalGap += ChronoUnit.DAYS.between(list[i - 1].start, list[i].start)
        }
        var totalLength = 0L
        for (episode in list) {
            totalLength += ChronoUnit.DAYS.between(episode.start, episode.end) + 1
        }

        val averageGap = maxOf(1L, Math.round(totalGap.toDouble() / (list.size - 1)))
        val averageLength = maxOf(1L, Math.round(totalLength.toDouble() / list.size))

        var start = list.last().start.plusDays(averageGap)
        val today = LocalDate.now()
        while (start.plusDays(averageLength).isBefore(today)) {
            start = start.plusDays(averageGap)
        }
        return Prediction(start, start.plusDays(averageLength))
    }

    /** 把日期写回本机存储 */
    private fun save() {
        prefs.edit()
            .putStringSet(KEY_DATES, days.map { it.toString() }.toSet())
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "periods"
        const val KEY_DATES = "period_days"

        /** 两段粉色日期中间最多断开几天，仍然算作同一次经期 */
        const val MAX_GAP_DAYS = 2L

        /** 计算预测时只用最近几段经期 */
        const val MAX_TRACKED_EPISODES = 6
    }
}
