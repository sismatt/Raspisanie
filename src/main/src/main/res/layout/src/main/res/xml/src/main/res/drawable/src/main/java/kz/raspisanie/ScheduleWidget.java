package kz.raspisanie;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Locale;

public class ScheduleWidget extends AppWidgetProvider {

    static final String TICK = "kz.raspisanie.TICK";

    static final String[] DAYS = {"Понедельник", "Вторник", "Среда", "Четверг", "Пятница"};

    // {предмет, кабинет}
    static final String[][][] S = {
        // Понедельник
        {{"Рус. литература", "303"}, {"Анг. язык", "208/313"}, {"Алгебра", "310"}, {"Химия", "301"},
         {"Физ-ра", ""}, {"Қазақ тілі мен әдеб.", "210/209"}, {"Основы права", "213"}},
        // Вторник
        {{"Анг. язык", "313/208"}, {"География", "202"}, {"Қазақ тілі мен әдеб.", "210/308"}, {"Геометрия", "310"},
         {"История Казахстана", "213"}, {"Рус. язык", "303"}, {"Физ-ра", ""}},
        // Среда
        {{"Биология", "201"}, {"Русская литература", "303"}, {"История Казахстана", "213"}, {"Худ. труд", ""},
         {"Алгебра", "310"}, {"Қазақ тілі мен әдеб.", "210/308"}, {"Закон и порядок / Личная безопасность", ""}},
        // Четверг
        {{"Физика", "302"}, {"Химия", "301"}, {"Русский язык", "303"}, {"Алгебра", "310"},
         {"Анг. язык", "313/207"}, {"Всемирная история", "213"}, {"Информатика", "216"}},
        // Пятница
        {{"Физ-ра", ""}, {"География", "202"}, {"Геометрия", "310"}, {"Биология", "201"},
         {"Рус. литература", "303"}, {"Физика", "302"}, {"Қазақ тілі мен әдеб.", "210/312"}}
    };

    // начало и конец уроков в минутах от полуночи
    static final int[][] T = {{480, 525}, {530, 575}, {585, 630}, {635, 680}, {690, 735}, {740, 785}, {790, 835}};

    static int[] times(int d, int i) {
        // 7-й урок в понедельник в 14:25
        return (d == 0 && i == 6) ? new int[]{865, 910} : T[i];
    }

    static String[] subj(String n) {
        if (n.startsWith("Закон")) return new String[]{"🛡️", "#6B7A8F"};
        if (n.startsWith("Основы права")) return new String[]{"⚖️", "#8A6F4E"};
        if (n.startsWith("Всемирная")) return new String[]{"🏛️", "#B38B4D"};
        if (n.startsWith("История")) return new String[]{"🏔️", "#C2813B"};
        if (n.startsWith("Худ")) return new String[]{"🎨", "#B365C4"};
        if (n.startsWith("Физ-ра")) return new String[]{"⚽", "#E0793A"};
        if (n.startsWith("Физика")) return new String[]{"⚡", "#5B6BD6"};
        if (n.startsWith("Алгебра")) return new String[]{"🧮", "#4A74D9"};
        if (n.startsWith("Геометрия")) return new String[]{"📐", "#3A86C8"};
        if (n.startsWith("Химия")) return new String[]{"🧪", "#3FA36B"};
        if (n.startsWith("Биология")) return new String[]{"🌿", "#6FA23A"};
        if (n.startsWith("География")) return new String[]{"🌍", "#2A9D8F"};
        if (n.startsWith("Информ")) return new String[]{"💻", "#8E6CD1"};
        if (n.startsWith("Анг")) return new String[]{"🇺🇸", "#4A4FB8"};
        if (n.startsWith("Қазақ")) return new String[]{"🇰🇿", "#2CA6D6"};
        if (n.contains("лит")) return new String[]{"📖", "#A8465A"};
        if (n.startsWith("Рус")) return new String[]{"✍️", "#C9524B"};
        return new String[]{"📚", "#8E8E93"};
    }

    static String hm(int x) {
        return String.format(Locale.US, "%02d:%02d", x / 60, x % 60);
    }

    static int dark(String hex) {
        int c = Color.parseColor(hex);
        return Color.rgb((int) (Color.red(c) * 0.55), (int) (Color.green(c) * 0.55), (int) (Color.blue(c) * 0.55));
    }

    static PendingIntent tick(Context c) {
        Intent i = new Intent(c, ScheduleWidget.class).setAction(TICK);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void update(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(c, ScheduleWidget.class));
        if (ids.length == 0) return;

        Calendar now = Calendar.getInstance();
        int dow = now.get(Calendar.DAY_OF_WEEK);
        int d = (dow >= Calendar.MONDAY && dow <= Calendar.FRIDAY) ? dow - Calendar.MONDAY : -1;
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        long nowMs = now.getTimeInMillis();
        long minStart = nowMs - now.get(Calendar.SECOND) * 1000L - now.get(Calendar.MILLISECOND);

        int cur = -1, nxt = -1;
        if (d >= 0) {
            for (int i = 0; i < S[d].length; i++) {
                int[] t = times(d, i);
                if (m >= t[0] && m < t[1]) { cur = i; break; }
                if (m < t[0]) { nxt = i; break; }
            }
        }

        String status, title, info, next, emoji, color, fmt = null;
        long target = -1, alarmAt;

        if (cur >= 0 || nxt >= 0) {
            int i = cur >= 0 ? cur : nxt;
            String[] l = S[d][i];
            String[] sj = subj(l[0]);
            int[] t = times(d, i);
            emoji = sj[0];
            color = sj[1];
            info = hm(t[0]) + "–" + hm(t[1]) + (l[1].isEmpty() ? "" : "  ·  каб. " + l[1]);
            if (cur >= 0) {
                status = "Сейчас · урок " + (i + 1);
                title = l[0];
                target = minStart + (t[1] - m) * 60000L;
                fmt = "до конца %s";
                if (i + 1 < S[d].length) {
                    next = "Дальше: " + S[d][i + 1][0] + " в " + hm(times(d, i + 1)[0]);
                } else {
                    next = "Это последний урок";
                }
            } else {
                status = (i == 0) ? "До первого урока" : "Перемена";
                title = "Дальше: " + l[0];
                target = minStart + (t[0] - m) * 60000L;
                fmt = "до начала %s";
                next = "";
            }
            alarmAt = target + 1000;
        } else {
            color = "#3A4A7A";
            next = "";
            if (d < 0) {
                status = "Выходной";
                title = "Отдыхай";
                emoji = "🎉";
                info = "Дальше: понедельник, с 08:00";
            } else {
                status = "Уроки закончились";
                title = "До завтра";
                emoji = "🌙";
                info = (d < 4)
                    ? "Завтра: " + DAYS[d + 1].toLowerCase(Locale.ROOT) + ", с 08:00"
                    : "Завтра выходной";
            }
            Calendar tm = Calendar.getInstance();
            tm.add(Calendar.DAY_OF_YEAR, 1);
            tm.set(Calendar.HOUR_OF_DAY, 0);
            tm.set(Calendar.MINUTE, 1);
            tm.set(Calendar.SECOND, 0);
            tm.set(Calendar.MILLISECOND, 0);
            alarmAt = tm.getTimeInMillis();
        }

        int bg = dark(color);
        PendingIntent pi = tick(c);
        for (int id : ids) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
            v.setInt(R.id.bg, "setColorFilter", bg);
            v.setTextViewText(R.id.emoji, emoji);
            v.setTextViewText(R.id.status, status);
            v.setTextViewText(R.id.title, title);
            v.setTextViewText(R.id.info, info);
            v.setTextViewText(R.id.next, next);
            if (target > 0) {
                v.setViewVisibility(R.id.timer, View.VISIBLE);
                v.setChronometerCountDown(R.id.timer, true);
                v.setChronometer(R.id.timer, SystemClock.elapsedRealtime() + (target - nowMs), fmt, true);
            } else {
                v.setViewVisibility(R.id.timer, View.GONE);
            }
            v.setOnClickPendingIntent(R.id.root, pi);
            mgr.updateAppWidget(id, v);
        }

        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmAt, pi);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        String a = i.getAction();
        if (TICK.equals(a) || Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_TIME_CHANGED.equals(a) || Intent.ACTION_TIMEZONE_CHANGED.equals(a)
                || Intent.ACTION_DATE_CHANGED.equals(a)) {
            update(c);
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        update(c);
    }

    @Override
    public void onEnabled(Context c) {
        update(c);
    }

    @Override
    public void onDisabled(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(tick(c));
    }

    /** Пустая иконка-запускалка: просто подсказывает, как добавить виджет. */
    public static class Opener extends Activity {
        @Override
        protected void onCreate(Bundle b) {
            super.onCreate(b);
            Toast.makeText(this, "Добавь виджет «Расписание 9Б»: долгое нажатие на рабочий стол → Виджеты",
                    Toast.LENGTH_LONG).show();
            finish();
        }
    }
}
