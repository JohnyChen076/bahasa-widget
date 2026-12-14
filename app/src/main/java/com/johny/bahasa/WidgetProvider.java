package com.johny.bahasa;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;

public class WidgetProvider extends AppWidgetProvider {
    static final String NEXT = "com.johny.bahasa.NEXT";
    static final String SHOW = "com.johny.bahasa.SHOW";
    static final String NO = "com.johny.bahasa.NO";
    static final String YES = "com.johny.bahasa.YES";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) update(ctx, mgr, id);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (a == null) return;
        SharedPreferences p = Trainer.prefs(ctx);
        int idx = p.getInt("w_idx", -1);
        switch (a) {
            case SHOW:
                p.edit().putBoolean("w_shown", true).apply();
                break;
            case NO:
            case YES:
                if (idx >= 0) Trainer.grade(ctx, idx, YES.equals(a) ? 2 : 0);
                // fall through
            case NEXT:
                p.edit().putInt("w_idx", Trainer.pick(ctx, idx)).putBoolean("w_shown", false).apply();
                break;
            default:
                return;
        }
        refreshAll(ctx);
    }

    static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, WidgetProvider.class));
        for (int id : ids) update(ctx, mgr, id);
    }

    static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences p = Trainer.prefs(ctx);
        JSONArray all = Trainer.sentences(ctx);
        int idx = p.getInt("w_idx", -1);
        if (idx < 0 || idx >= all.length()) {
            idx = Trainer.pick(ctx, -1);
            p.edit().putInt("w_idx", idx).apply();
        }
        JSONArray row = all.optJSONArray(idx);
        if (row == null) row = new JSONArray();
        boolean shown = p.getBoolean("w_shown", false);

        RemoteViews v = new RemoteViews(ctx.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.cat, row.optString(0, ""));
        v.setTextViewText(R.id.zh, row.optString(1, ""));
        v.setTextViewText(R.id.id_text, row.optString(2, ""));
        v.setTextViewText(R.id.hint, row.optString(3, ""));
        v.setViewVisibility(R.id.answer, shown ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.row_ask, shown ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.row_grade, shown ? View.VISIBLE : View.GONE);

        int done = Trainer.todayCount(ctx), goal = Trainer.goal(ctx);
        v.setProgressBar(R.id.ring, 100, Math.min(100, done * 100 / goal), false);
        v.setTextViewText(R.id.count, String.valueOf(done));
        v.setTextViewText(R.id.goal, "/ " + goal);
        int s = Trainer.streak(ctx);
        v.setTextViewText(R.id.streak, done >= goal ? "今日達標・連續 " + s + " 天" : "連續 " + s + " 天");

        v.setOnClickPendingIntent(R.id.btn_show, bc(ctx, SHOW));
        v.setOnClickPendingIntent(R.id.btn_next, bc(ctx, NEXT));
        v.setOnClickPendingIntent(R.id.btn_no, bc(ctx, NO));
        v.setOnClickPendingIntent(R.id.btn_yes, bc(ctx, YES));
        Intent open = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.head, PendingIntent.getActivity(ctx, 1, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        mgr.updateAppWidget(id, v);
    }

    private static PendingIntent bc(Context ctx, String action) {
        Intent i = new Intent(ctx, WidgetProvider.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, action.hashCode(), i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
