package com.yueyue.calendar

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView

/**
 * App 的唯一界面。它把五样东西连起来：
 * - 顶部标题（显示哪一年哪一月）
 * - 中间的日历（CalendarView）
 * - 日历下面的信息行：「回到当日」「说明」「下次经期」
 * - 底部的「月 / 年」切换
 */
class MainActivity : Activity() {

    private lateinit var calendar: CalendarView
    private lateinit var title: TextView
    private lateinit var tabMonth: TextView
    private lateinit var tabYear: TextView
    private lateinit var nextPeriod: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        calendar = findViewById(R.id.calendar)
        title = findViewById(R.id.title)
        tabMonth = findViewById(R.id.tab_month)
        tabYear = findViewById(R.id.tab_year)
        nextPeriod = findViewById(R.id.next_period)

        // 把经期记录交给日历使用
        calendar.store = PeriodStore(applicationContext)
        calendar.onChanged = { refresh() }
        calendar.onMonthOpened = { refresh() }

        // 顶部的「‹」「›」：切换上一个月 / 下一个月
        findViewById<TextView>(R.id.prev).setOnClickListener { calendar.move(-1) }
        findViewById<TextView>(R.id.next).setOnClickListener { calendar.move(1) }

        // 点中间的标题：回到今天所在的月份
        title.setOnClickListener { calendar.showToday() }

        // 信息行左边的「回到当日」：同样回到今天，位置在拇指容易够到的地方
        findViewById<TextView>(R.id.btn_today).setOnClickListener { calendar.showToday() }

        // 底部切换月视图 / 年视图
        tabMonth.setOnClickListener { calendar.setMode(CalendarView.MODE_MONTH); refresh() }
        tabYear.setOnClickListener { calendar.setMode(CalendarView.MODE_YEAR); refresh() }

        // 信息行中间的「说明」：点开弹出一个窗口，显示使用方法和预测算法
        findViewById<TextView>(R.id.help).setOnClickListener { showHelp() }

        // 手机旋转屏幕等导致界面重建时，恢复之前看到的位置
        if (savedInstanceState != null) {
            calendar.setMode(savedInstanceState.getInt(KEY_MODE, CalendarView.MODE_MONTH))
            calendar.showMonth(
                savedInstanceState.getInt(KEY_YEAR, calendar.shownYear),
                savedInstanceState.getInt(KEY_MONTH, calendar.shownMonth)
            )
        }

        refresh()
    }

    /** 根据日历当前的状态，更新标题、底部按钮和「下次经期」文字 */
    private fun refresh() {
        val isMonth = calendar.mode == CalendarView.MODE_MONTH
        title.text = if (isMonth) "${calendar.shownYear}年${calendar.shownMonth}月" else "${calendar.shownYear}年"

        tabMonth.setBackgroundResource(if (isMonth) R.drawable.bg_tab else 0)
        tabYear.setBackgroundResource(if (isMonth) 0 else R.drawable.bg_tab)
        tabMonth.setTypeface(null, if (isMonth) Typeface.BOLD else Typeface.NORMAL)
        tabYear.setTypeface(null, if (isMonth) Typeface.NORMAL else Typeface.BOLD)
        // 选中的胶囊显示白字，未选中显示深棕字
        tabMonth.setTextColor(if (isMonth) getColor(R.color.white) else getColor(R.color.brown))
        tabYear.setTextColor(if (isMonth) getColor(R.color.brown) else getColor(R.color.white))

        // 信息行右边：下次经期的开始日；记录不满两段时给引导文字
        val prediction = calendar.store?.prediction()
        nextPeriod.text = if (prediction != null) {
            getString(R.string.next_period_fmt, prediction.start.monthValue, prediction.start.dayOfMonth)
        } else {
            getString(R.string.next_period_empty)
        }
    }

    /** 弹出「说明」窗口。文字放在可以滚动的容器里，屏幕小的时候也能全部看到 */
    private fun showHelp() {
        val message = listOf(
            R.string.help_how_to_use,
            R.string.help_prediction,
            R.string.help_notice,
            R.string.help_privacy
        ).joinToString("\n\n") { getString(it) }

        val body = TextView(this).apply {
            text = message
            setPadding(60, 30, 60, 30)
            textSize = 15f
        }
        val scroller = ScrollView(this).apply { addView(body) }

        AlertDialog.Builder(this)
            .setTitle(R.string.help_title)
            .setView(scroller)
            .setPositiveButton(R.string.help_ok, null)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_MODE, calendar.mode)
        outState.putInt(KEY_YEAR, calendar.shownYear)
        outState.putInt(KEY_MONTH, calendar.shownMonth)
    }

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_YEAR = "year"
        const val KEY_MONTH = "month"
    }
}
