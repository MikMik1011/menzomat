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
import st.misa.menzomat.ui.platform.YearForm

@Composable
internal fun WidgetContent(
    state: MealsWidgetState,
    colors: WidgetColors,
    strings: WidgetStrings,
    dates: DateFormatter,
    textMeasure: TextMeasure,
    placement: Placement,
    openApp: Action?,
) {
    val size = designSize(LocalSize.current, placement.realSizeByBreakpoint)
    val layout = layoutFor(size)
    var root = GlanceModifier.fillMaxSize().appWidgetBackground().widgetBackground(colors.background)
    if (openApp != null) root = root.clickable(openApp)
    Box(modifier = root, contentAlignment = Alignment.Center) {
        when (state) {
            MealsWidgetState.NoCard -> Prompt(R.drawable.widget_ic_nfc, strings.tapCard, layout, colors.content, tinyIcon = 24.dp, tinyLines = 2)
            MealsWidgetState.Unrecognized -> Prompt(R.drawable.widget_ic_card_off, strings.unrecognizedCard, layout, colors.content, tinyIcon = 20.dp, tinyLines = 3)
            is MealsWidgetState.Meals -> {
                val showHeader = size.height >= WidgetSizes.Small.height
                val shortMonthNames = dates.shortMonths(state)
                val longMonthNames = dates.longMonths(state)
                val cashRsd = state.cashRsd
                when (layout) {
                    Layout.Tiny -> NextMeal(state, colors, strings)
                    Layout.Column -> MealColumn(state, colors, strings, ColumnStyle.Regular, textMeasure.columnContent(shortMonthNames, size, ColumnStyle.Regular, state))
                    Layout.TallColumn -> MealColumn(state, colors, strings, ColumnStyle.Tall, textMeasure.columnContent(shortMonthNames, size, ColumnStyle.Tall, state))
                    Layout.Small -> HeaderAndCounters(
                        state, colors, strings, textMeasure.headerMonth(shortMonthNames, size, HeaderStyle.Small, cashRsd, strings).takeIf { showHeader }, HeaderStyle.Small,
                    )
                    Layout.Rows -> MealRows(
                        state, colors, strings, textMeasure.headerMonth(shortMonthNames, size, HeaderStyle.Rows, cashRsd, strings), textMeasure.rowsExtraLine(state, size),
                    )
                    Layout.Wide -> HeaderAndCounters(
                        state, colors, strings, textMeasure.headerMonth(longMonthNames, size, HeaderStyle.Wide, cashRsd, strings).takeIf { showHeader }, HeaderStyle.Wide,
                    )
                    Layout.Large -> {
                        val extraRows = textMeasure.extraRows(state, size, strings, placement.isOnLockScreen)
                        val counterStyle = if (placement.isOnLockScreen) textMeasure.lockScreenCounters(state, size, strings, extraRows) else CounterStyle.Regular
                        LargeCounters(
                            state, colors, strings, textMeasure.headerMonth(longMonthNames, size, HeaderStyle.Large, cashRsd, strings), extraRows, counterStyle,
                        )
                    }
                }
            }
        }
    }
}

/** A header's month and cash pill, and the padding either side of them: what the month has to fit between. */
private enum class HeaderStyle(val horizontalPadding: Dp, val verticalPadding: Dp, val monthTextSize: TextUnit, val pillStyle: PillStyle) {
    Small(10.dp, 6.dp, 12.sp, PillStyle.Small),
    Rows(12.dp, 12.dp, 12.sp, PillStyle.Small),
    Wide(16.dp, 6.dp, 13.sp, PillStyle.Medium),
    Large(16.dp, 14.dp, 15.sp, PillStyle.Large),
}

/** The least space between the month and the cash pill. */
private val HeaderGap = 6.dp

/** The month that fits next to the cash: with the whole year, its last two digits or none, or the long name where there is room. */
private fun TextMeasure.headerMonth(months: List<String>, size: DpSize, style: HeaderStyle, cash: Int?, strings: WidgetStrings): String {
    val room = size.width - style.horizontalPadding * 2 - pillWidth(cash, style.pillStyle, strings) - HeaderGap
    return firstFitting(months, room) { width(it, style.monthTextSize, mediumWeight = true) } ?: months.lastOrNull().orEmpty()
}

private enum class ColumnStyle(val verticalPadding: Dp, val numberTextSize: TextUnit) {
    Regular(10.dp, 22.sp),
    Tall(14.dp, 28.sp),
}

private val ColumnHorizontalPadding = 4.dp
private val ColumnMonthTextSize = 12.sp
private val ColumnMonthGap = 3.dp
private val ColumnLabelTextSize = 11.sp

/** The least space left between the top and each meal in a column or the rows; with less, something is left out. */
private val StackGap = 6.dp

private val ExtraLineTextSize = 12.sp
private val ExtraLineIconSize = 12.dp
private val ExtraLineIconGap = 2.dp
private val ExtraLineGap = 6.dp
private val ExtraLineTopGap = 2.dp

/** Under a meal's name in a 1×3 or a 2×3: the meals left to buy and, when there are any, those for next month. */
private class ExtraLine(val mealsLeftToBuy: MealBalance, val nextMonthMeals: MealBalance?)

/** The extra lines to try, the fullest first: with next month, then left to buy alone. */
private fun MealsWidgetState.Meals.extraLines(): List<ExtraLine> {
    val leftToBuy = mealsLeftToBuy ?: return emptyList()
    return listOfNotNull(nextMonthMeals?.let { ExtraLine(leftToBuy, it) }, ExtraLine(leftToBuy, null))
}

private class ColumnContent(val monthText: String?, val extras: ExtraLine?, val showsCash: Boolean)

/**
 * What the column has room for without crowding the meals. A 1×3 adds the meals left to buy and for next month under
 * each meal; when the column is tight, next month goes first, then left to buy, then the month, then the cash.
 * A month that is not known or does not fit leaves room for the rest.
 */
private fun TextMeasure.columnContent(months: List<String>, size: DpSize, style: ColumnStyle, state: MealsWidgetState.Meals): ColumnContent {
    val monthText = firstFitting(months, size.width - ColumnHorizontalPadding * 2) { width(it, ColumnMonthTextSize, mediumWeight = true) }
    val hasCash = state.cashRsd != null
    val extras = (if (style == ColumnStyle.Tall) state.extraLines() else emptyList()) + null
    val candidates = extras.map { ColumnContent(monthText, it, hasCash) } + listOfNotNull(
        ColumnContent(null, null, hasCash).takeIf { monthText != null },
        ColumnContent(null, null, showsCash = false).takeIf { hasCash },
    )
    return candidates.firstOrNull { columnFits(it, size, style) } ?: ColumnContent(null, null, showsCash = false)
}

private fun TextMeasure.columnFits(content: ColumnContent, size: DpSize, style: ColumnStyle): Boolean {
    val extras = content.extras
    if (extras != null && extraLineWidth(extras) > size.width - ColumnHorizontalPadding * 2) return false
    val topParts = listOfNotNull(content.monthText?.let { height(ColumnMonthTextSize) }, pillHeight(PillStyle.Small).takeIf { content.showsCash })
    val topHeight = if (topParts.isEmpty()) null else topParts.fold(0.dp) { sum, part -> sum + part } + ColumnMonthGap * (topParts.size - 1)
    val extraLineHeight = if (extras != null) ExtraLineTopGap + max(ExtraLineIconSize, height(ExtraLineTextSize)) else 0.dp
    val mealHeight = height(style.numberTextSize) + height(ColumnLabelTextSize) + extraLineHeight
    return stackFits(size.height - style.verticalPadding * 2, listOfNotNull(topHeight, mealHeight, mealHeight, mealHeight), StackGap)
}

private fun TextMeasure.extraLineWidth(extras: ExtraLine): Dp {
    fun partWidth(meals: MealBalance) = ExtraLineIconSize + ExtraLineIconGap + Meal.entries.maxOf { width(meals[it].toString(), ExtraLineTextSize, mediumWeight = true) }
    return partWidth(extras.mealsLeftToBuy) + (extras.nextMonthMeals?.let { ExtraLineGap + partWidth(it) } ?: 0.dp)
}

/** The month abbreviated, with less of the year each: "Dec 2026", "Dec '26", "Dec". */
private fun DateFormatter.shortMonths(state: MealsWidgetState.Meals): List<String> =
    state.balanceMonth?.let { month -> YearForm.entries.map { shortMonth(month, it) } }.orEmpty()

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
    val countColor = if (state.isExpired) colors.muted else colors.content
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
            Text(count.toString(), style = TextStyle(countColor, 28.sp, FontWeight.Medium), maxLines = 1)
            Text(strings.mealName(meal), style = TextStyle(colors.content, 11.sp), maxLines = 1)
        }
    }
}

/**
 * 1×2 and 1×3, resized only: the month and the cash on top, then the three meals in a column, each name under its
 * count, and on a 1×3 the meals left to buy and for next month under that.
 */
@Composable
private fun MealColumn(state: MealsWidgetState.Meals, colors: WidgetColors, strings: WidgetStrings, style: ColumnStyle, content: ColumnContent) {
    val countColor = if (state.isExpired) colors.muted else colors.content
    val monthText = content.monthText
    val extras = content.extras
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = ColumnHorizontalPadding, vertical = style.verticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val cash = state.cashRsd.takeIf { content.showsCash }
        if (monthText != null || cash != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (monthText != null) {
                    Text(monthText, style = TextStyle(colors.content, ColumnMonthTextSize, FontWeight.Medium), maxLines = 1)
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
                Text(state.meals[meal].toString(), style = TextStyle(countColor, style.numberTextSize, FontWeight.Medium), maxLines = 1)
                Text(strings.mealName(meal), style = TextStyle(colors.content, ColumnLabelTextSize), maxLines = 1)
                if (extras != null) ExtraLineView(extras, meal, colors.content)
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
    Spacer(GlanceModifier.height(ExtraLineTopGap))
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
    Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(ExtraLineIconSize), colorFilter = ColorFilter.tint(color))
    Spacer(GlanceModifier.width(ExtraLineIconGap))
    Text(count.toString(), style = TextStyle(color, ExtraLineTextSize, FontWeight.Medium), maxLines = 1)
}

/**
 * 2×2 and taller, resized only: the header on top, then one row per meal with its name left and its count right, and
 * from 3 rows on, under the name, the meals left to buy and for next month, as in the 1×3.
 */
@Composable
private fun MealRows(state: MealsWidgetState.Meals, colors: WidgetColors, strings: WidgetStrings, monthText: String, extras: ExtraLine?) {
    val countColor = if (state.isExpired) colors.muted else colors.content
    val style = HeaderStyle.Rows
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = style.horizontalPadding, vertical = style.verticalPadding)) {
        Header(monthText, style.monthTextSize, colors.content) {
            state.cashRsd?.let { CashPill(it, colors, strings, style.pillStyle) }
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
                    Text(strings.mealName(meal), style = TextStyle(colors.content, RowLabelTextSize), maxLines = 1)
                    if (extras != null) ExtraLineView(extras, meal, colors.content)
                }
                Text(count.toString(), style = TextStyle(countColor, RowCountTextSize, FontWeight.Medium), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.defaultWeight())
    }
}

private val RowLabelTextSize = 13.sp
private val RowCountTextSize = 24.sp

/** The least space between what is under a meal's name and its count. */
private val RowCountGap = 8.dp

/** From 3 rows on, the fullest extra line that fits beside the widest count without crowding the rows. */
private fun TextMeasure.rowsExtraLine(state: MealsWidgetState.Meals, size: DpSize): ExtraLine? {
    if (size.height < WidgetSizes.TallRows.height) return null
    val style = HeaderStyle.Rows
    val widestCount = Meal.entries.maxOf { width(state.meals[it].toString(), RowCountTextSize, mediumWeight = true) }
    val room = size.width - style.horizontalPadding * 2 - widestCount - RowCountGap
    val rowHeight = max(height(RowLabelTextSize) + ExtraLineTopGap + max(ExtraLineIconSize, height(ExtraLineTextSize)), height(RowCountTextSize))
    return state.extraLines().firstOrNull { line ->
        extraLineWidth(line) <= room && stackFits(size.height - style.verticalPadding * 2, listOf(headerHeight(style), rowHeight, rowHeight, rowHeight), StackGap)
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
    val countColor = if (state.isExpired) colors.muted else colors.content
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = style.horizontalPadding, vertical = style.verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (monthText != null) {
            Header(monthText, style.monthTextSize, colors.content) {
                state.cashRsd?.let { CashPill(it, colors, strings, style.pillStyle) }
            }
            Spacer(GlanceModifier.height(4.dp))
        }
        Counters(state.meals, strings, countColor, colors.content, numberSize = 20.sp, labelSize = 11.sp)
    }
}

/** 3×2 and larger: the header on top, the counters large in the space under it, and from 3 rows on the rows under them. */
@Composable
private fun LargeCounters(
    state: MealsWidgetState.Meals,
    colors: WidgetColors,
    strings: WidgetStrings,
    monthText: String,
    extraRows: ExtraRows?,
    counterStyle: CounterStyle,
) {
    val countColor = if (state.isExpired) colors.muted else colors.content
    val style = HeaderStyle.Large
    Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = style.horizontalPadding, vertical = style.verticalPadding)) {
        Header(monthText, style.monthTextSize, colors.content) {
            state.cashRsd?.let { CashPill(it, colors, strings, style.pillStyle) }
        }
        if (extraRows == null) {
            Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.Center) {
                Counters(state.meals, strings, countColor, colors.content, numberSize = counterStyle.numberTextSize, labelSize = counterStyle.labelTextSize)
            }
        } else {
            // The free space in parts of 2 above the counters, 2 between them and the rows, and 1 under the rows.
            Spacer(GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.defaultWeight())
            Counters(state.meals, strings, countColor, colors.content, numberSize = counterStyle.numberTextSize, labelSize = counterStyle.labelTextSize)
            Spacer(GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.defaultWeight())
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                extraRows.rows.forEachIndexed { index, row ->
                    if (index > 0) Spacer(GlanceModifier.height(ExtraRowGap))
                    ExtraRowView(row, extraRows.style, colors.content)
                }
            }
            Spacer(GlanceModifier.defaultWeight())
        }
    }
}

/** Three numbers lined up under the counters, marked by an icon instead of a sentence, as in the app. */
private class ExtraRow(val icon: Int, val meals: MealBalance, val description: String)

private class ExtraRows(val rows: List<ExtraRow>, val style: ExtraRowStyle)

/** Large where there is room; small where the first number would come too close to the icon. */
private enum class ExtraRowStyle(val textSize: TextUnit, val iconSize: Dp) {
    Large(24.sp, 24.dp),
    Small(18.sp, 20.dp),
}

private val ExtraRowGap = 8.dp

/** The least space between a row's icon and its first number. */
private val ExtraRowIconGap = 4.dp

/**
 * Left to buy, and next month when there are meals for it, from 3 rows on or on the lock screen ([showsExtraRows]). A
 * row that would crowd the counters (at a large font size) is left out, next month first.
 */
private fun TextMeasure.extraRows(state: MealsWidgetState.Meals, size: DpSize, strings: WidgetStrings, isOnLockScreen: Boolean): ExtraRows? {
    if (!showsExtraRows(size.height, WidgetBreakpoints.rows, isOnLockScreen)) return null
    val rows = listOfNotNull(
        state.mealsLeftToBuy?.let { ExtraRow(R.drawable.widget_ic_cart, it, strings.leftToBuyDescription(it)) },
        state.nextMonthMeals?.let { ExtraRow(R.drawable.widget_ic_calendar, it, strings.nextMonthDescription(it)) },
    )
    val headerStyle = HeaderStyle.Large
    val topHeights = listOf(headerHeight(headerStyle), height(CounterStyle.Regular.numberTextSize) + height(CounterStyle.Regular.labelTextSize))
    val firstColumnMiddle = (size.width - headerStyle.horizontalPadding * 2) / 6
    for (rowCount in rows.size downTo 1) {
        for (style in ExtraRowStyle.entries) {
            val shownRows = rows.take(rowCount)
            val widestFirstNumber = shownRows.maxOf { width(it.meals[Meal.Breakfast].toString(), style.textSize, mediumWeight = true) }
            val clearOfIcon = firstColumnMiddle - widestFirstNumber / 2 >= style.iconSize + ExtraRowIconGap
            val rowHeight = extraRowHeight(style)
            if (clearOfIcon && stackFits(size.height - headerStyle.verticalPadding * 2, topHeights + shownRows.map { rowHeight }, ExtraRowGap)) {
                return ExtraRows(shownRows, style)
            }
        }
    }
    return null
}

private fun TextMeasure.headerHeight(style: HeaderStyle): Dp = max(height(style.monthTextSize), pillHeight(style.pillStyle))

private fun TextMeasure.extraRowHeight(style: ExtraRowStyle): Dp = max(style.iconSize, height(style.textSize))

/** The counters for the room a lock screen slot leaves under the header and over [extraRows]. */
private fun TextMeasure.lockScreenCounters(state: MealsWidgetState.Meals, size: DpSize, strings: WidgetStrings, extraRows: ExtraRows?): CounterStyle {
    val style = HeaderStyle.Large
    val room = DpSize(size.width - style.horizontalPadding * 2, size.height - style.verticalPadding * 2 - headerHeight(style))
    val extraRowsHeight = extraRows?.let { extraRowHeight(it.style) * it.rows.size + ExtraRowGap * (it.rows.size - 1) }
    return lockScreenCounters(room, Meal.entries.map { state.meals[it].toString() }, Meal.entries.map(strings::mealName), extraRowsHeight)
}

@Composable
private fun ExtraRowView(row: ExtraRow, style: ExtraRowStyle, color: ColorProvider) {
    Box(
        modifier = GlanceModifier.fillMaxWidth().semantics { contentDescription = row.description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Image(ImageProvider(row.icon), contentDescription = null, modifier = GlanceModifier.size(style.iconSize), colorFilter = ColorFilter.tint(color))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Meal.entries.forEach { meal ->
                Text(
                    row.meals[meal].toString(),
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color, style.textSize, FontWeight.Medium, textAlign = TextAlign.Center),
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
private fun Counters(meals: MealBalance, strings: WidgetStrings, countColor: ColorProvider, labelColor: ColorProvider, numberSize: TextUnit, labelSize: TextUnit) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        Meal.entries.forEach { meal ->
            Column(
                modifier = GlanceModifier.defaultWeight().semantics { contentDescription = "${strings.mealName(meal)}: ${meals[meal]}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    meals[meal].toString(),
                    style = TextStyle(countColor, numberSize, FontWeight.Medium, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
                Text(
                    strings.mealName(meal),
                    style = TextStyle(labelColor, labelSize, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
    }
}

private enum class PillStyle(
    val textSize: TextUnit,
    val iconSize: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val iconGap: Dp,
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
    if (rsd == null) 0.dp else style.horizontalPadding * 2 + style.iconSize + style.iconGap + width(style.label(rsd, strings), style.textSize, mediumWeight = true)

private fun TextMeasure.pillHeight(style: PillStyle): Dp = max(style.iconSize, height(style.textSize)) + style.verticalPadding * 2

@Composable
private fun CashPill(rsd: Int, colors: WidgetColors, strings: WidgetStrings, style: PillStyle) {
    Row(
        modifier = GlanceModifier
            .background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(colors.highlight))
            .padding(horizontal = style.horizontalPadding, vertical = style.verticalPadding)
            .semantics { contentDescription = strings.cashDescription(rsd) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(R.drawable.widget_ic_cash),
            contentDescription = null,
            modifier = GlanceModifier.size(style.iconSize),
            colorFilter = ColorFilter.tint(colors.onHighlight),
        )
        Spacer(GlanceModifier.width(style.iconGap))
        Text(
            style.label(rsd, strings),
            style = TextStyle(colors.onHighlight, style.textSize, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** No card, or one no profile knows: an icon and what to do, in a row where the widget is one cell high and wide. */
@Composable
private fun Prompt(icon: Int, text: String, layout: Layout, color: ColorProvider, tinyIcon: Dp, tinyLines: Int) {
    val iconOfSize = @Composable { size: Dp ->
        Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(size), colorFilter = ColorFilter.tint(color))
    }
    when (layout) {
        Layout.Tiny, Layout.Column, Layout.TallColumn -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            iconOfSize(tinyIcon)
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
            val isWide = layout == Layout.Wide
            iconOfSize(if (isWide) 28.dp else 24.dp)
            Spacer(GlanceModifier.width(if (isWide) 10.dp else 8.dp))
            Text(text, style = TextStyle(color, if (isWide) 15.sp else 13.sp, FontWeight.Medium), maxLines = 2)
        }
        Layout.Rows, Layout.Large -> Column(
            modifier = GlanceModifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            iconOfSize(40.dp)
            Spacer(GlanceModifier.height(8.dp))
            Text(text, style = TextStyle(color, 15.sp, FontWeight.Medium, textAlign = TextAlign.Center), maxLines = 2)
        }
    }
}
