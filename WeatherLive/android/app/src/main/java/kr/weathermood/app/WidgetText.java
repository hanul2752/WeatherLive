package kr.weathermood.app;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.util.TypedValue;
import android.widget.RemoteViews;

import org.xmlpull.v1.XmlPullParser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Widget text follows the phone's font size only up to {@link #MAX}: the cells have a fixed size, so
 * larger text would be cut off or overlap.
 */
final class WidgetText {
    static final float MAX = 1.15f;
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private static final Map<Integer, List<Size>> SIZES = new HashMap<>();

    private WidgetText() {}

    /** The phone's font scale, capped. */
    static float scale(Context context) {
        return Math.min(MAX, context.getResources().getConfiguration().fontScale);
    }

    /** A text size given in sp, as dp with the capped scale. */
    static float dp(Context context, float sp) {
        return sp * scale(context);
    }

    /** Resets every sp text size in the layout (and its includes) to the capped scale, when the phone's is larger. */
    static void cap(Context context, RemoteViews views, int layout) {
        if (context.getResources().getConfiguration().fontScale <= MAX) {
            return;
        }
        for (Size e : sizes(context, layout)) {
            views.setTextViewTextSize(e.id, TypedValue.COMPLEX_UNIT_DIP, e.sp * MAX);
        }
    }

    private static synchronized List<Size> sizes(Context context, int layout) {
        List<Size> found = SIZES.get(layout);
        if (found == null) {
            found = new ArrayList<>();
            read(context, layout, found);
            SIZES.put(layout, found);
        }
        return found;
    }

    private static void read(Context context, int layout, List<Size> out) {
        try (XmlResourceParser p = context.getResources().getLayout(layout)) {
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev != XmlPullParser.START_TAG) {
                    continue;
                }
                if ("include".equals(p.getName())) {
                    int inner = p.getAttributeResourceValue(null, "layout", 0);
                    if (inner != 0) {
                        read(context, inner, out);
                    }
                    continue;
                }
                String tag = p.getName();
                if (!"TextView".equals(tag) && !"TextClock".equals(tag)) {
                    continue;
                }
                int id = p.getAttributeResourceValue(ANDROID, "id", 0);
                String size = p.getAttributeValue(ANDROID, "textSize");
                // Views that shrink their own text to fit (autoSize) are left alone.
                if (id != 0
                        && size != null
                        && size.endsWith("sp")
                        && p.getAttributeValue(ANDROID, "autoSizeTextType") == null) {
                    out.add(new Size(id, Float.parseFloat(size.substring(0, size.length() - 2))));
                }
            }
        } catch (Exception e) {
            // Leave the sizes as they are.
        }
    }

    /** A text view's id and its size in sp (an id kept as an int: a float would round it to another view's). */
    private static final class Size {
        final int id;
        final float sp;

        Size(int id, float sp) {
            this.id = id;
            this.sp = sp;
        }
    }
}
