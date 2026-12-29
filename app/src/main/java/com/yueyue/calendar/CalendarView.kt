package com.yueyue.calendar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.min

/**
 * 日历本体。它负责两件事：
 * 1. 把日历画出来。V1.1 起是「奶油白果冻风」：奶油白背景、深棕粗体数字、
 *    圆角软糖小方块，经期是粉色果冻块，今天是暖灰块加粉色描边（今天恰逢经期
 *    则是粉块加深粉描边），预测日是半透明珍珠灰蓝块。年视图里同样显示数字。
 * 2. 接收手指的操作：月视图里点日期是记录或取消经期；年视图里点某个月会进入那个月；
 *    左右滑动可以切换月份（年视图下切换年份）。
 *
 * 注意：这里的颜色常量与 res/values/colors.xml 是同一套色板，改色时两处同步。
 */
class CalendarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        const val MODE_MONTH = 0
        const val MODE_YEAR = 1

        // ---------- 奶油白果冻风色板 ----------
        private const val COLOR_BLOCK = 0xFFFEFBF5.toInt()      // 普通日期软块：奶白
        private const val COLOR_PINK = 0xFFF4A9BA.toInt()       // 经期软块：粉色果冻
        private const val COLOR_PINK_DEEP = 0xFFE57D97.toInt()  // 今天恰逢经期时的深粉描边
        private const val COLOR_TODAY_GRAY = 0xFFE3DED4.toInt()  // 今天软块：暖灰
        private const val COLOR_PREDICT = 0xB8C5CEE4.toInt()    // 预测软块：半透明珍珠灰蓝
        private const val COLOR_BROWN = 0xFF5D4037.toInt()      // 日期数字：深棕
        private const val COLOR_HEADER = 0xFF8D6E63.toInt()     // 星期栏文字：浅棕
        private const val COLOR_SHADOW = 0x14000000.toInt()     // 软块底下的柔和投影

        private val WEEK_LABELS = arrayOf("一", "二", "三", "四", "五", "六", "日")
    }

    /** 现在显示的是月视图还是年视图 */
    var mode = MODE_MONTH
        private set

    /** 现在显示的年份和月份 */
    var shownYear = LocalDate.now().year
        private set
    var shownMonth = LocalDate.now().monthValue
        private set

    /** 经期记录，由界面层交给日历使用 */
    var store: PeriodStore? = null

    /** 显示的年月或模式变化后，通知界面更新标题 */
    var onChanged: (() -> Unit)? = null

    /** 年视图里点了某个月之后，通知界面层 */
    var onMonthOpened: (() -> Unit)? = null

    // ---------- 画图用的工具 ----------
    private val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
    }

    // ---------- 手指按下时的位置，用来判断是不是「点了一下」 ----------
    private var downX = 0f
    private var downY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // ---------- 月视图的格子尺寸，画的时候记下来，点击时用 ----------
    private var monthHeaderHeight = 0f
    private var monthRowHeight = 0f
    private var monthFirstDayOffset = 0

    /** 切换月视图或年视图 */
    fun setMode(newMode: Int) {
        if (mode != newMode) {
            mode = newMode
            invalidate()
        }
    }

    /** 显示某一年、某一个月 */
    fun showMonth(year: Int, month: Int) {
        shownYear = year
        shownMonth = month
        invalidate()
        onChanged?.invoke()
    }

    /** 回到今天所在的月份 */
    fun showToday() {
        val today = LocalDate.now()
        showMonth(today.year, today.monthValue)
    }

    /** 翻到上一个月或下一个月（年视图下则是上一年或下一年） */
    fun move(delta: Int) {
        if (mode == MODE_MONTH) {
            val total = shownYear * 12 + (shownMonth - 1) + delta
            shownYear = total / 12
            shownMonth = total % 12 + 1
        } else {
            shownYear += delta
        }
        invalidate()
        onChanged?.invoke()
    }

    override fun onDraw(canvas: Canvas) {
        val prediction = store?.prediction()
        if (mode == MODE_MONTH) {
            drawMonth(canvas, prediction)
        } else {
            drawYear(canvas, prediction)
        }
    }

    /** 把 dp 换成像素 */
    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    /**
     * 画一颗软糖小方块：底下先垫一层偏移的柔和浅影做出浮起感，
     * 再画圆角块体，最后按需要加描边。
     */
    private fun drawBlock(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        fill: Int,
        border: Int?,
        borderWidth: Float
    ) {
        val left = cx - w / 2f
        val top = cy - h / 2f
        val right = cx + w / 2f
        val bottom = cy + h / 2f
        val radius = min(w, h) * 0.36f
        val drop = min(dp(2f), h * 0.12f)

        blockPaint.style = Paint.Style.FILL
        blockPaint.color = COLOR_SHADOW
        canvas.drawRoundRect(left, top + drop, right, bottom + drop, radius, radius, blockPaint)
        blockPaint.color = fill
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, blockPaint)

        if (border != null && borderWidth > 0f) {
            blockPaint.style = Paint.Style.STROKE
            blockPaint.strokeWidth = borderWidth
            blockPaint.color = border
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, blockPaint)
            blockPaint.style = Paint.Style.FILL
        }
    }

    /**
     * 按日期的类型画软块。优先级和 V1.0 一致：经期 > 今天 > 预测。
     * 经期：粉色果冻块；今天恰逢经期：再加深粉描边。
     * 今天（普通日）：暖灰块加粉色描边。
     * 预测：半透明珍珠灰蓝块。普通：奶白块。
     */
    private fun drawDayBlock(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        day: LocalDate,
        prediction: Prediction?,
        borderWidth: Float
    ) {
        val isPeriod = store?.isPeriodDay(day) == true
        val isToday = day == LocalDate.now()
        val isPredict = !isPeriod && prediction != null && prediction.contains(day)
        when {
            isPeriod -> drawBlock(
                canvas, cx, cy, w, h, COLOR_PINK,
                if (isToday) COLOR_PINK_DEEP else null,
                if (isToday) borderWidth else 0f
            )
            isToday -> drawBlock(canvas, cx, cy, w, h, COLOR_TODAY_GRAY, COLOR_PINK, borderWidth)
            isPredict -> drawBlock(canvas, cx, cy, w, h, COLOR_PREDICT, null, 0f)
            else -> drawBlock(canvas, cx, cy, w, h, COLOR_BLOCK, null, 0f)
        }
    }

    // ---------- 月视图 ----------
    private fun drawMonth(canvas: Canvas, prediction: Prediction?) {
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        val yearMonth = YearMonth.of(shownYear, shownMonth)

        // 这个月第一天前面要空几格（周一开始，所以周一前面不空格）
        monthFirstDayOffset = yearMonth.atDay(1).dayOfWeek.value - 1
        val rows = (monthFirstDayOffset + yearMonth.lengthOfMonth() + 6) / 7

        val cellWidth = viewWidth / 7f
        monthHeaderHeight = viewHeight * 0.085f
        monthRowHeight = (viewHeight - monthHeaderHeight) / rows

        // 最上面一行：每个星期字坐一颗奶白小胶囊
        val pillWidth = cellWidth * 0.66f
        val pillHeight = monthHeaderHeight * 0.7f
        labelPaint.textSize = pillHeight * 0.5f
        labelPaint.color = COLOR_HEADER
        labelPaint.textAlign = Paint.Align.CENTER
        for (i in 0 until 7) {
            val centerX = (i + 0.5f) * cellWidth
            val centerY = monthHeaderHeight * 0.5f
            drawBlock(canvas, centerX, centerY, pillWidth, pillHeight, COLOR_BLOCK, null, 0f)
            canvas.drawText(
                WEEK_LABELS[i],
                centerX,
                centerY - (labelPaint.descent() + labelPaint.ascent()) / 2f,
                labelPaint
            )
        }

        // 日期软块：竖向圆角小枕头，数字深棕粗体
        val blockWidth = cellWidth * 0.74f
        val blockHeight = min(monthRowHeight * 0.82f, blockWidth * 1.35f)
        textPaint.textSize = min(blockWidth, blockHeight) * 0.44f
        for (i in 0 until rows * 7) {
            val dayNumber = i - monthFirstDayOffset + 1
            if (dayNumber < 1 || dayNumber > yearMonth.lengthOfMonth()) continue

            val centerX = (i % 7 + 0.5f) * cellWidth
            val centerY = monthHeaderHeight + (i / 7 + 0.5f) * monthRowHeight

            drawDayBlock(canvas, centerX, centerY, blockWidth, blockHeight, yearMonth.atDay(dayNumber), prediction, dp(1.5f))
            textPaint.color = COLOR_BROWN
            canvas.drawText(
                dayNumber.toString(),
                centerX,
                centerY - (textPaint.descent() + textPaint.ascent()) / 2f,
                textPaint
            )
        }
    }

    // ---------- 年视图 ----------
    private fun drawYear(canvas: Canvas, prediction: Prediction?) {
        val cellWidth = width / 3f
        val cellHeight = height / 4f
        val margin = min(cellWidth, cellHeight) * 0.06f

        // 每个小月历左上角的「1月」「2月」等标题
        labelPaint.textAlign = Paint.Align.LEFT
        labelPaint.textSize = cellHeight * 0.11f
        labelPaint.color = COLOR_BROWN

        for (month in 1..12) {
            val yearMonth = YearMonth.of(shownYear, month)
            val left = ((month - 1) % 3) * cellWidth
            val top = ((month - 1) / 3) * cellHeight

            canvas.drawText(
                "${month}月",
                left + margin,
                top + cellHeight * 0.14f - (labelPaint.descent() + labelPaint.ascent()) / 2f,
                labelPaint
            )

            // 小月历里的日期：V1.1 起显示数字（不再用灰点），每格是一颗小圆角软块
            val offset = yearMonth.atDay(1).dayOfWeek.value - 1
            val columnWidth = (cellWidth - margin * 2) / 7f
            val rowHeight = (cellHeight * 0.76f) / 6f
            val blockSize = min(columnWidth, rowHeight) * 0.9f

            textPaint.textSize = blockSize * 0.52f
            for (day in 1..yearMonth.lengthOfMonth()) {
                val index = offset + day - 1
                val centerX = left + margin + (index % 7 + 0.5f) * columnWidth
                val centerY = top + cellHeight * 0.24f + (index / 7 + 0.5f) * rowHeight

                drawDayBlock(canvas, centerX, centerY, blockSize, blockSize, yearMonth.atDay(day), prediction, dp(1f))
                textPaint.color = COLOR_BROWN
                canvas.drawText(
                    day.toString(),
                    centerX,
                    centerY - (textPaint.descent() + textPaint.ascent()) / 2f,
                    textPaint
                )
            }
        }
    }

    // ---------- 手指点击 ----------
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val deltaX = event.x - downX
                val deltaY = event.y - downY
                if (abs(deltaX) > swipeMinDistance && abs(deltaX) > abs(deltaY) * 1.5f) {
                    handleSwipe(deltaX)
                } else {
                    val isTap = abs(deltaX) < touchSlop && abs(deltaY) < touchSlop
                    if (isTap) handleTap(event.x, event.y)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** 手指横向滑动多远才算「滑动」，而不是「点一下」 */
    private val swipeMinDistance: Float
        get() = width * 0.12f

    /** 手指在日历上横向滑动：向左滑看下一个月（年视图下是下一年），向右滑看上一个 */
    private fun handleSwipe(deltaX: Float) {
        move(if (deltaX < 0) 1 else -1)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun handleTap(x: Float, y: Float) {
        performClick()
        if (mode == MODE_MONTH) {
            handleMonthTap(x, y)
        } else {
            handleYearTap(x, y)
        }
    }

    /** 月视图里点了某个日期：记录或取消经期 */
    private fun handleMonthTap(x: Float, y: Float) {
        val periodStore = store ?: return
        if (y < monthHeaderHeight) return

        val yearMonth = YearMonth.of(shownYear, shownMonth)
        val column = (x / (width / 7f)).toInt()
        val row = ((y - monthHeaderHeight) / monthRowHeight).toInt()
        val dayNumber = row * 7 + column - monthFirstDayOffset + 1
        if (dayNumber < 1 || dayNumber > yearMonth.lengthOfMonth()) return

        periodStore.toggle(yearMonth.atDay(dayNumber))
        invalidate()
        onChanged?.invoke()
    }

    /** 年视图里点了某个月：进入那个月的月视图 */
    private fun handleYearTap(x: Float, y: Float) {
        val column = (x / (width / 3f)).toInt().coerceIn(0, 2)
        val row = (y / (height / 4f)).toInt().coerceIn(0, 3)
        shownMonth = row * 3 + column + 1
        mode = MODE_MONTH
        invalidate()
        onMonthOpened?.invoke()
    }
}
