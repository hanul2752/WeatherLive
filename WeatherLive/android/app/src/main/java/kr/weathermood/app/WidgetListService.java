package kr.weathermood.app;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Supplies the rows (six hours or six days each) of the scrolling widgets. */
public final class WidgetListService extends RemoteViewsService {
    static final String EXTRA_MODE = "mode";

    /** Set for the one-cell-high widgets, whose rows are sized to fill the list. */
    static final String EXTRA_PAGED = "paged";

    /** Set for the clock widgets, whose list is the lower half of the widget: rows fill it, with the rain chance. */
    static final String EXTRA_HALF = "half";

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(
                getApplicationContext(),
                "days".equals(intent.getStringExtra(EXTRA_MODE)),
                intent.getBooleanExtra(EXTRA_PAGED, false),
                intent.getBooleanExtra(EXTRA_HALF, false),
                intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    private static final class Factory implements RemoteViewsFactory {
        private final Context context;
        private final boolean days;
        private final boolean paged;
        private final boolean half;
        private final int widgetId;
        private float pageDp;
        private float cellDp;
        private List<JSONObject[]> hourRows = new ArrayList<>();
        private List<WeeklyDays.Day[]> dayRows = new ArrayList<>();
        private String nowStamp = "";
        private LocalDate today = LocalDate.now(KmaLogic.KST);

        Factory(Context context, boolean days, boolean paged, boolean half, int widgetId) {
            this.context = context;
            this.days = days;
            this.paged = paged;
            this.half = half;
            this.widgetId = widgetId;
        }

        /**
         * Height of the list in dp: the widget's height less the footer line, so that one row is
         * one page and neither end of the scroll leaves a row cut off.
         */
        private float pageHeight() {
            Bundle o = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId);
            boolean land =
                    context.getResources().getConfiguration().orientation
                            == Configuration.ORIENTATION_LANDSCAPE;
            int hDp =
                    o == null
                            ? 0
                            : o.getInt(
                                    land
                                            ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                                            : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
                                    0);
            if (hDp <= 0) {
                return 0;
            }
            if (half) {
                // The list has half the widget's height (layout weights 50:50).
                return Math.max(40, hDp * 0.5f);
            }
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            Paint p = new Paint();
            p.setTextSize(
                    TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP, WidgetText.dp(context, 10), dm));
            Paint.FontMetricsInt fm = p.getFontMetricsInt();
            // Text line plus its 5dp bottom padding, and a little slack: the rows centre their
            // content, so a
            // page a dp short only shows background at the ends, never a cut-off row.
            float footerDp = (fm.bottom - fm.top) / dm.density + 6.5f;
            return Math.max(40, hDp - footerDp);
        }

        /** Width of one of the seven cells in dp (the widget less its side padding), or 0 if unknown. */
        private float cellWidth() {
            Bundle o = AppWidgetManager.getInstance(context).getAppWidgetOptions(widgetId);
            boolean land =
                    context.getResources().getConfiguration().orientation
                            == Configuration.ORIENTATION_LANDSCAPE;
            int wDp =
                    o == null
                            ? 0
                            : o.getInt(
                                    land
                                            ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                                            : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
                                    0);
            return wDp <= 0 ? 0 : (wDp - 24) / 7f;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            pageDp = paged || half ? pageHeight() : 0;
            cellDp = cellWidth();
            nowStamp = WidgetRows.nowStamp();
            today = LocalDate.now(KmaLogic.KST);
            JSONObject forecast = ForecastRepository.load(context);
            if (days) {
                // Days: one row of seven, no scrolling.
                List<WeeklyDays.Day[]> all =
                        WidgetRows.dayRows(
                                WeeklyDays.build(forecast, WeeklyRepository.load(context), today));
                dayRows = new ArrayList<>(all.subList(0, Math.min(1, all.size())));
            } else {
                // Hours: the first seven and one more row below.
                List<JSONObject[]> all = WidgetRows.hourRows(forecast, nowStamp);
                hourRows = new ArrayList<>(all.subList(0, Math.min(2, all.size())));
            }
        }

        @Override
        public void onDestroy() {}

        @Override
        public int getCount() {
            return days ? dayRows.size() : hourRows.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (days) {
                return position < dayRows.size()
                        ? WidgetRows.dayRow(
                                context, dayRows.get(position), today, pageDp, half, cellDp)
                        : null;
            }
            return position < hourRows.size()
                    ? WidgetRows.hourRow(
                            context, hourRows.get(position), nowStamp, pageDp, half, cellDp)
                    : null;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
