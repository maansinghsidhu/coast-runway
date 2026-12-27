package com.northfield.coastrunway.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.northfield.coastrunway.MainActivity
import com.northfield.coastrunway.R
import com.northfield.coastrunway.data.preferences.UserPreferencesRepository
import com.northfield.coastrunway.data.preferences.UserPreferencesState
import java.util.Locale
import kotlin.math.roundToInt

class CoastRunwayGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = UserPreferencesRepository(context).getSnapshot()
        provideContent {
            GlanceTheme {
                CoastRunwayWidgetContent(context = context, state = prefs)
            }
        }
    }
}

@Composable
private fun CoastRunwayWidgetContent(
    context: Context,
    state: UserPreferencesState,
) {
    val progressFraction = (state.widgetCoastProgressPct / 100.0).toFloat().coerceIn(0f, 1f)
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val surfaceBg = ColorProvider(Color(0xFFF7F8F6))
    val primaryColor = ColorProvider(Color(0xFF1B6B4A))
    val trackColor = ColorProvider(Color(0xFFD4EFE2))
    val inkPrimary = ColorProvider(Color(0xFF131A17))
    val inkMuted = ColorProvider(Color(0xFF44514B))
    val ochreAccent = ColorProvider(Color(0xFF9A4D00))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(surfaceBg)
            .cornerRadius(16.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.widgetScenarioName,
                style = TextStyle(
                    color = inkMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            val pctText = String.format(Locale.US, "%.0f%%", state.widgetCoastProgressPct)
            Text(
                text = context.getString(R.string.widget_coast_pct_fmt, pctText),
                style = TextStyle(
                    color = primaryColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
        LinearProgressIndicator(
            progress = progressFraction,
            modifier = GlanceModifier.fillMaxWidth().height(8.dp),
            color = primaryColor,
            backgroundColor = trackColor,
        )
        Spacer(modifier = GlanceModifier.height(10.dp))
        WidgetFooterMetrics(
            context = context,
            state = state,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            ochreAccent = ochreAccent,
        )
    }
}

@Composable
private fun WidgetFooterMetrics(
    context: Context,
    state: UserPreferencesState,
    inkPrimary: ColorProvider,
    inkMuted: ColorProvider,
    ochreAccent: ColorProvider,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = context.getString(R.string.widget_freedom_date),
                style = TextStyle(color = inkMuted, fontSize = 11.sp),
            )
            Text(
                text = context.getString(
                    R.string.widget_age_year_fmt,
                    state.widgetFreedomAge,
                    state.widgetFreedomYear,
                ),
                style = TextStyle(
                    color = inkPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = context.getString(R.string.widget_safe_draw),
                style = TextStyle(color = inkMuted, fontSize = 11.sp),
            )
            val drawText = String.format(Locale.US, "$%,d", state.widgetSafeMonthlyDraw.roundToInt())
            Text(
                text = context.getString(R.string.widget_per_month_fmt, drawText),
                style = TextStyle(
                    color = ochreAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

class CoastRunwayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CoastRunwayGlanceWidget()
}
