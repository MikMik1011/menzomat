package st.misa.menzomat.widget

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import st.misa.menzomat.card.domain.model.Meal
import st.misa.menzomat.card.domain.model.MealBalance
import st.misa.menzomat.card.domain.model.get
import st.misa.menzomat.card.presentation.widget.MealsWidgetState
import st.misa.menzomat.shared.R
import st.misa.menzomat.ui.platform.DateFormatter
import st.misa.menzomat.ui.platform.ShortYear

@Composable
internal fun WidgetContent(
    state: MealsWidgetState,
    colors: WidgetColors,
    strings: WidgetStrings,
    dates: DateFormatter,
    textMeasure: TextMeasure,
    realSizeByBreakpoint: Map<DpSize, DpSize>,
    openApp: Action?,
) {
    val size = designSize(LocalSize.current, realSizeByBreakpoint)
    val layout = layoutFor(size)
    var root = GlanceModifier.fillMaxSize().appWidgetBackground().widgetBackground(colors.background)
    if (openApp != null) root = root.clickable(openApp)
    Box(modifier = root, contentAlignment = Alignment.Center) {
        when (state) {
            MealsWidgetState.NoCard -> Prompt(R.drawable.widget_ic_nfc, strings.tapCard, layout, colors.content, tinyIcon = 24.dp, tinyLines = 2)
            MealsWidgetState.Unrecognized -> Prompt(R.drawable.widget_ic_card_off, strings.unrecognizedCard, layout, colors.content, tinyIcon = 20.dp, tinyLines = 3)
            is MealsWidgetState.Meals -> {
                val showHeader = size.height >= WidgetSizes.Small.height
                val short = dates.shortMonths(state)
                val long = dates.longMonths(state)
                val cash = state.cashRsd
                when (layout) {
                    Layout.Tiny -> NextMeal(state, colors, strings)
                    Layout.Column -> MealColumn(state, colors, strings, ColumnStyle.Regular, textMeasure.columnContent(short, size, ColumnStyle.Regular, state))
                    Layout.TallColumn -> MealColumn(state, colors, strings, ColumnStyle.Tall, textMeasure.columnContent(short, size, ColumnStyle.Tall, state))
                    Layout.Small -> HeaderAndCounters(
                        state, colors, strings, textMeasure.headerMonth(short, size, HeaderStyle.Small, cash, strings).takeIf { showHeader }, HeaderStyle.Small,
                    )
                    Layout.Rows -> MealRows(
                        state, colors, strings, textMeasure.headerMonth(short, size, HeaderStyle.Rows, cash, strings), textMeasure.rowsExtraLine(state, size),
                    )
                    Layout.Wide -> HeaderAndCounters(
                        state, colors, strings, textMeasure.headerMonth(long, size, HeaderStyle.Wide, cash, strings).takeIf { showHeader }, HeaderStyle.Wide,
                    )
                    Layout.Large -> LargeCounters(
                        state, colors, strings, textMeasure.headerMonth(long, size, HeaderStyle.Large, cash, strings), textMeasure.extraRows(state, size, strings),
                    )
                }
            }
        }
    }
}

/** A header's month and cash pill, and the padding either side of them: what the month has to fit between. */
private enum class HeaderStyle(val horizontal: Dp, val vertical: Dp, val monthSize: TextUnit, val pill: PillStyle) {
    Small(10.dp, 6.dp, 12.sp, PillStyle.Small),
    Rows(12.dp, 12.dp, 12.sp, PillStyle.Small),
    Wide(16.dp, 6.dp, 13.sp, PillStyle.Medium),
    Large(16.dp, 14.dp, 15.sp, PillStyle.Large),
}

/** The least space between the month and the cash pill. */
private val HeaderGap = 6.dp

/** The month that fits next to the cash: with the whole year, its last two digits or none, or the long name where there is room. */
private fun TextMeasure.headerMonth(months: List<String>, size: DpSize, style: HeaderStyle, cash: Int?, strings: WidgetStrings): String {
    val room = size.width - style.horizontal * 2 - pillWidth(cash, style.pill, strings) - HeaderGap
    return firstFitting(months, room) { width(it, style.monthSize, mediumWeight = true) } ?: months.lastOrNull().orEmpty()
}

private enum class ColumnStyle(val vertical: Dp, val numberSize: TextUnit) {
    Regular(10.dp, 22.sp),
    Tall(14.dp, 28.sp),
}

private val ColumnHorizontal = 4.dp
private val ColumnMonthSize = 12.sp
private val ColumnMonthGap = 3.dp
private val ColumnLabelSize = 11.sp

/** The least space left between the top and each meal in a column or the rows; with less, something is left out. */
private val StackGap = 6.dp

private val ExtraLineSize = 12.sp
private val ExtraLineIcon = 12.dp
private val ExtraLineIconGap = 2.dp
private val ExtraLineGap = 6.dp
private val ExtraLineTop = 2.dp

/** Under a meal's name in a 1×3 or a 2×3: the meals left to buy and, when there are any, those for next month. */
private class ExtraLine(val mealsLeftToBuy: MealBalance, val nextMonthMeals: MealBalance?)

/** The extra lines to try, the fullest first: with next month, then left to buy alone. */
private fun MealsWidgetState.Meals.extraLines(): List<ExtraLine> {
    val leftToBuy = mealsLeftToBuy ?: return emptyList()
    return listOfNotNull(nextMonthMeals?.let { ExtraLine(leftToBuy, it) }, ExtraLine(leftToBuy, null))
}

private class ColumnContent(val monthText: String?, val extras: ExtraLine?)

/**
 * What the column has room for without crowding the meals. A 1×3 adds the meals left to buy and for next month under
 * each meal; when the column is tight, next month goes first, then left to buy, then the month.
 */
private fun TextMeasure.columnContent(months: List<String>, size: DpSize, style: ColumnStyle, state: MealsWidgetState.Meals): ColumnContent {
    val monthText = firstFitting(months, size.width - ColumnHorizontal * 2) { width(it, ColumnMonthSize, mediumWeight = true) }
        ?: return ColumnContent(null, null)
    val extras = if (style == ColumnStyle.Tall) state.extraLines() else emptyList()
    return (extras + null).map { ColumnContent(monthText, it) }.firstOrNull { columnFits(it, size, style, state.cashRsd) } ?: ColumnContent(null, null)
}

private fun TextMeasure.columnFits(content: ColumnContent, size: DpSize, style: ColumnStyle, cash: Int?): Boolean {
    val extras = content.extras
    if (extras != null && extraLineWidth(extras) > size.width - ColumnHorizontal * 2) return false
    val top = height(ColumnMonthSize) + if (cash != null) ColumnMonthGap + pillHeight(PillStyle.Small) else 0.dp
    val extraLine = if (extras != null) ExtraLineTop + max(ExtraLineIcon, height(ExtraLineSize)) else 0.dp
    val meal = height(style.numberSize) + height(ColumnLabelSize) + extraLine
    return stackFits(size.height - style.vertical * 2, listOf(top, meal, meal, meal), StackGap)
}

private fun TextMeasure.extraLineWidth(extras: ExtraLine): Dp {
    fun part(meals: MealBalance) = ExtraLineIcon + ExtraLineIconGap + Meal.entries.maxOf { width(meals[it].toString(), ExtraLineSize, mediumWeight = true) }
    return part(extras.mealsLeftToBuy) + (extras.nextMonthMeals?.let { ExtraLineGap + part(it) } ?: 0.dp)
}

/** The month abbreviated, with less of the year each: "Dec 2026", "Dec '26", "Dec". */
private fun DateFormatter.shortMonths(state: MealsWidgetState.Meals): List<String> =
    state.balanceMonth?.let { month -> ShortYear.entries.map { shortMonth(month, it) } }.orEmpty()

/** "December 2026" first, then the short forms for when it does not fit. */
private fun DateFormatter.longMonths(state: MealsWidgetState.Meals): List<String> =
    state.balanceMonth?.let { listOf(monthAndYear(it)) + shortMonths(state) }.orEmpty()

/** The launcher's own corner radius from Android 12 on; before that a rounded shape in the same color. */
private fun GlanceModifier.widgetBackground(color: ColorProvider): GlanceModifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        background(color).cornerRadius(android.R.dimen.system_app_widget_background_radius)
    } else {
        background(ImageProvider(R.drawable.widget_background), colorFilter = ColorFilter.tint(color))
    }

/** 1×1: the cash on top, then the meal that is served next, its name under its count as in every other size. */
@Composable
private fun NextMeal(state: MealsWidgetState.Meals, colors: WidgetColors, strings: WidgetStrings) {
    val meal = state.nextMeal?.meal ?: Meal.Lunch
    val color = if (state.isMonthOver) colors.muted else colors.content
    val count = state.meals[meal]
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.cashRsd?.let {
            CashPill(it, colors, strings, PillStyle.Small)
            Spacer(GlanceModifier.height(2.dp))
        }
        Column(
            modifier = GlanceModifier.semantics { contentDescription = "${strings.mealName(meal)}: $count" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(count.toString(), style = TextStyle(color, 28.sp, FontWeight.Medium), maxLines = 1)
            Text(strings.mealName(meal), style = TextStyle(color, 11.sp), maxLines = 1)
        }
    }
}

/**
 * 1×2 and 1×3, resized only: the month and the cash on top, then the three meals in a column, each name under its
 * count, and on a 1×3 the meals left to buy and for next month under that.
 */
@Composable
private fun MealColumn(state: MealsWidgetState.Meals, colors: WidgetColors, strings: WidgetStrings, style: ColumnStyle, content: ColumnContent) {
    val color = if (state.isMonthOver) colors.muted else colors.content
    val monthText = content.monthText
    val extras = content.extras
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = ColumnHorizontal, vertical = style.vertical),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val cash = state.cashRsd
        if (monthText != null || cash != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (monthText != null) {
                    Text(monthText, style = TextStyle(color, ColumnMonthSize, FontWeight.Medium), maxLines = 1)
                    if (cash != null) Spacer(GlanceModifier.height(ColumnMonthGap))
                }
                if (cash != null) CashPill(cash, colors, strings, PillStyle.Small)
            }
            Spacer(GlanceModifier.defaultWeight())
        }
        Meal.entries.forEachIndexed { index, meal ->
            if (index > 0) Spacer(GlanceModifier.defaultWeight())
            val description = strings.mealDescription(meal, state.meals[meal], extras)
            Column(
                modifier = GlanceModifier.semantics { contentDescription = description },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(state.meals[meal].toString(), style = TextStyle(color, style.numberSize, FontWeight.Medium), maxLines = 1)
                Text(strings.mealName(meal), style = TextStyle(color, ColumnLabelSize), maxLines = 1)
                if (extras != null) ExtraLineView(extras, meal, color)
            }
        }
    }
}

/** "Breakfast: 12", with what the extra line shows: ", Left to buy: 4, For next month: 0". */
private fun WidgetStrings.mealDescription(meal: Meal, count: Int, extras: ExtraLine?): String = buildString {
    append("${mealName(meal)}: $count")
    extras?.let { append(", ${leftToBuyDescription(it.mealsLeftToBuy[meal])}") }
    extras?.nextMonthMeals?.let { append(", ${nextMonthDescription(it[meal])}") }
}

@Composable
private fun ExtraLineView(extras: ExtraLine, meal: Meal, color: ColorProvider) {
    Spacer(GlanceModifier.height(ExtraLineTop))
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconAndCount(R.drawable.widget_ic_cart, extras.mealsLeftToBuy[meal], color)
        extras.nextMonthMeals?.let {
            Spacer(GlanceModifier.width(ExtraLineGap))
            IconAndCount(R.drawable.widget_ic_calendar, it[meal], color)
        }
    }
}

@Composable
private fun IconAndCount(icon: Int, count: Int, color: ColorProvider) {
    Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(ExtraLineIcon), colorFilter = ColorFilter.tint(color))
    Spacer(GlanceModifier.width(ExtraLineIconGap))
    Text(count.toString(), style = TextStyle(color, ExtraLineSize, FontWeight.Medium), maxLines = 1)
}

/**
 * 2×2 and taller, resized only: the header on top, then one row per meal with its name left and its count right, and
 * from 3 rows on, under the name, the meals left to buy and for next month, as in the 1×3.
 */
@Composable
private fun MealRows(state: MealsWidgetState.Meals, colors: WidgetColors, strings: WidgetStrings, monthText: String, extras: ExtraLine?) {
    val color = if (state.isMonthOver) colors.muted else colors.content
    val style = HeaderStyle.Rows
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = style.horizontal, vertical = style.vertical)) {
        Header(monthText, style.monthSize, color) {
            state.cashRsd?.let { CashPill(it, colors, strings, style.pill) }
        }
        Meal.entries.forEach { meal ->
            val count = state.meals[meal]
            val description = strings.mealDescription(meal, count, extras)
            Spacer(GlanceModifier.defaultWeight())
            Row(
                modifier = GlanceModifier.fillMaxWidth().semantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(strings.mealName(meal), style = TextStyle(color, RowLabelSize), maxLines = 1)
                    if (extras != null) ExtraLineView(extras, meal, color)
                }
                Text(count.toString(), style = TextStyle(color, RowCountSize, FontWeight.Medium), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.defaultWeight())
    }
}

private val RowLabelSize = 13.sp
private val RowCountSize = 24.sp

/** The least space between what is under a meal's name and its count. */
private val RowCountGap = 8.dp

/** From 3 rows on, the fullest extra line that fits beside the widest count without crowding the rows. */
private fun TextMeasure.rowsExtraLine(state: MealsWidgetState.Meals, size: DpSize): ExtraLine? {
    if (size.height < WidgetSizes.TallRows.height) return null
    val style = HeaderStyle.Rows
    val count = Meal.entries.maxOf { width(state.meals[it].toString(), RowCountSize, mediumWeight = true) }
    val room = size.width - style.horizontal * 2 - count - RowCountGap
    val header = max(height(style.monthSize), pillHeight(style.pill))
    val row = max(height(RowLabelSize) + ExtraLineTop + max(ExtraLineIcon, height(ExtraLineSize)), height(RowCountSize))
    return state.extraLines().firstOrNull { line ->
        extraLineWidth(line) <= room && stackFits(size.height - style.vertical * 2, listOf(header, row, row, row), StackGap)
    }
}

/** 2×1 and 4×1: the header over the three counters, or the counters alone when the row is short. */
@Composable
private fun HeaderAndCounters(
    state: MealsWidgetState.Meals,
    colors: WidgetColors,
    strings: WidgetStrings,
    monthText: String?,
    style: HeaderStyle,
) {
    val color = if (state.isMonthOver) colors.muted else colors.content
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = style.horizontal, vertical = style.vertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (monthText != null) {
            Header(monthText, style.monthSize, color) {
                state.cashRsd?.let { CashPill(it, colors, strings, style.pill) }
            }
            Spacer(GlanceModifier.height(4.dp))
        }
        Counters(state.meals, strings, color, numberSize = 20.sp, labelSize = 11.sp)
    }
}

/** 4×2 and taller: the header on top, the counters large in the space under it, and from 3 rows on the rows under them. */
@Composable
private fun LargeCounters(state: MealsWidgetState.Meals, colors: WidgetColors, strings: WidgetStrings, monthText: String, extra: ExtraRows?) {
    val color = if (state.isMonthOver) colors.muted else colors.content
    val style = HeaderStyle.Large
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = style.horizontal, vertical = style.vertical)) {
        Header(monthText, style.monthSize, color) {
            state.cashRsd?.let { CashPill(it, colors, strings, style.pill) }
        }
        if (extra == null) {
            Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.Center) {
                Counters(state.meals, strings, color, numberSize = LargeNumberSize, labelSize = LargeLabelSize)
            }
        } else {
            // The free space in parts of 2 above the counters, 2 between them and the rows, and 1 under the rows.
            Spacer(GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.defaultWeight())
            Counters(state.meals, strings, color, numberSize = LargeNumberSize, labelSize = LargeLabelSize)
            Spacer(GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.defaultWeight())
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                extra.rows.forEachIndexed { index, row ->
                    if (index > 0) Spacer(GlanceModifier.height(ExtraRowGap))
                    ExtraRowView(row, extra.style, color)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
        }
    }
}

private val LargeNumberSize = 40.sp
private val LargeLabelSize = 12.sp

/** Three numbers lined up under the counters, marked by an icon instead of a sentence, as in the app. */
private class ExtraRow(val icon: Int, val meals: MealBalance, val description: String)

private class ExtraRows(val rows: List<ExtraRow>, val style: ExtraRowStyle)

/** Large where there is room; small where the first number would come too close to the icon. */
private enum class ExtraRowStyle(val text: TextUnit, val icon: Dp) {
    Large(24.sp, 24.dp),
    Small(18.sp, 20.dp),
}

private val ExtraRowGap = 8.dp

/** The least space between a row's icon and its first number. */
private val ExtraRowIconGap = 4.dp

/**
 * Left to buy, and next month when there are meals for it, from 3 rows on. A row that would crowd the counters (at a
 * large font size) is left out, next month first.
 */
private fun TextMeasure.extraRows(state: MealsWidgetState.Meals, size: DpSize, strings: WidgetStrings): ExtraRows? {
    if (size.height < WidgetSizes.TallLarge.height) return null
    val rows = listOfNotNull(
        state.mealsLeftToBuy?.let { ExtraRow(R.drawable.widget_ic_cart, it, strings.leftToBuyDescription(it)) },
        state.nextMonthMeals?.let { ExtraRow(R.drawable.widget_ic_calendar, it, strings.nextMonthDescription(it)) },
    )
    val header = HeaderStyle.Large
    val top = listOf(max(height(header.monthSize), pillHeight(header.pill)), height(LargeNumberSize) + height(LargeLabelSize))
    val firstColumnMiddle = (size.width - header.horizontal * 2) / 6
    for (count in rows.size downTo 1) {
        for (style in ExtraRowStyle.entries) {
            val shown = rows.take(count)
            val firstNumber = shown.maxOf { width(it.meals[Meal.Breakfast].toString(), style.text, mediumWeight = true) }
            val clearOfIcon = firstColumnMiddle - firstNumber / 2 >= style.icon + ExtraRowIconGap
            val row = max(style.icon, height(style.text))
            if (clearOfIcon && stackFits(size.height - header.vertical * 2, top + shown.map { row }, ExtraRowGap)) {
                return ExtraRows(shown, style)
            }
        }
    }
    return null
}

@Composable
private fun ExtraRowView(row: ExtraRow, style: ExtraRowStyle, color: ColorProvider) {
    Box(
        modifier = GlanceModifier.fillMaxWidth().semantics { contentDescription = row.description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Image(ImageProvider(row.icon), contentDescription = null, modifier = GlanceModifier.size(style.icon), colorFilter = ColorFilter.tint(color))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Meal.entries.forEach { meal ->
                Text(
                    row.meals[meal].toString(),
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color, style.text, FontWeight.Medium, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Header(monthText: String, monthSize: TextUnit, color: ColorProvider, pill: @Composable () -> Unit) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            monthText,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color, monthSize, FontWeight.Medium),
            maxLines = 1,
        )
        pill()
    }
}

@Composable
private fun Counters(meals: MealBalance, strings: WidgetStrings, color: ColorProvider, numberSize: TextUnit, labelSize: TextUnit) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        Meal.entries.forEach { meal ->
            Column(
                modifier = GlanceModifier.defaultWeight().semantics { contentDescription = "${strings.mealName(meal)}: ${meals[meal]}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    meals[meal].toString(),
                    style = TextStyle(color, numberSize, FontWeight.Medium, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
                Text(
                    strings.mealName(meal),
                    style = TextStyle(color, labelSize, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}

private enum class PillStyle(
    val text: TextUnit,
    val icon: Dp,
    val horizontal: Dp,
    val vertical: Dp,
    val gap: Dp,
    /** The narrow sizes drop "RSD". */
    val withCurrency: Boolean,
) {
    Small(11.sp, 12.dp, 6.dp, 1.dp, 2.dp, withCurrency = false),
    Medium(11.sp, 12.dp, 8.dp, 2.dp, 3.dp, withCurrency = true),
    Large(12.sp, 14.dp, 9.dp, 3.dp, 3.dp, withCurrency = true),
    ;

    fun label(rsd: Int, strings: WidgetStrings): String = if (withCurrency) strings.cashValue(rsd) else rsd.toString()
}

private fun TextMeasure.pillWidth(rsd: Int?, style: PillStyle, strings: WidgetStrings): Dp =
    if (rsd == null) 0.dp else style.horizontal * 2 + style.icon + style.gap + width(style.label(rsd, strings), style.text, mediumWeight = true)

private fun TextMeasure.pillHeight(style: PillStyle): Dp = max(style.icon, height(style.text)) + style.vertical * 2

@Composable
private fun CashPill(rsd: Int, colors: WidgetColors, strings: WidgetStrings, style: PillStyle) {
    Row(
        modifier = GlanceModifier
            .background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(colors.highlight))
            .padding(horizontal = style.horizontal, vertical = style.vertical)
            .semantics { contentDescription = strings.cashDescription(rsd) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(R.drawable.widget_ic_cash),
            contentDescription = null,
            modifier = GlanceModifier.size(style.icon),
            colorFilter = ColorFilter.tint(colors.onHighlight),
        )
        Spacer(GlanceModifier.width(style.gap))
        Text(
            style.label(rsd, strings),
            style = TextStyle(colors.onHighlight, style.text, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** No card, or one no profile knows: an icon and what to do, in a row where the widget is one cell high and wide. */
@Composable
private fun Prompt(icon: Int, text: String, layout: Layout, color: ColorProvider, tinyIcon: Dp, tinyLines: Int) {
    val image = @Composable { size: Dp ->
        Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(size), colorFilter = ColorFilter.tint(color))
    }
    when (layout) {
        Layout.Tiny, Layout.Column, Layout.TallColumn -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            image(tinyIcon)
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text,
                style = TextStyle(color, 11.sp, FontWeight.Medium, textAlign = TextAlign.Center),
                maxLines = if (layout == Layout.Tiny) tinyLines else tinyLines + 1,
            )
        }
        Layout.Small, Layout.Wide -> Row(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val wide = layout == Layout.Wide
            image(if (wide) 28.dp else 24.dp)
            Spacer(GlanceModifier.width(if (wide) 10.dp else 8.dp))
            Text(text, style = TextStyle(color, if (wide) 15.sp else 13.sp, FontWeight.Medium), maxLines = 2)
        }
        Layout.Rows, Layout.Large -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            image(40.dp)
            Spacer(GlanceModifier.height(8.dp))
            Text(text, style = TextStyle(color, 15.sp, FontWeight.Medium, textAlign = TextAlign.Center), maxLines = 2)
        }
    }
}
