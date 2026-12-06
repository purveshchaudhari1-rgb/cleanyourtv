package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.SeekBar;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/** Optional Home dashboard widgets: Bapupura weather and date-indexed personal notes. */
final class HomeWidgets {
    private static final String PREFS = "home_dashboard";
    private static final double LAT = 23.44987;
    private static final double LON = 72.64342;
    private final Activity activity;
    private final FrameLayout root;
    private final float d;
    private TextView weatherText;
    private TextView noteText;
    private View weatherCard;
    private View noteCard;

    private HomeWidgets(Activity activity, FrameLayout root) {
        this.activity = activity;
        this.root = root;
        this.d = activity.getResources().getDisplayMetrics().density;
    }

    static void attach(Activity activity, FrameLayout root) {
        HomeWidgets widgets = new HomeWidgets(activity, root);
        widgets.addWeather();
        widgets.addNotes();
        widgets.refreshWeather();
        RecyclerView grid = activity.findViewById(R.id.grid);
        if (grid != null) {
            Runnable syncScroll = () -> {
                float y = -grid.computeVerticalScrollOffset();
                if (widgets.weatherCard != null) widgets.weatherCard.setTranslationY(y);
                if (widgets.noteCard != null) widgets.noteCard.setTranslationY(y);
            };
            grid.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override public void onScrolled(RecyclerView rv, int dx, int dy) { syncScroll.run(); }
            });
            grid.post(syncScroll);
        }
    }

    private int dp(float v) { return (int) (v * d + 0.5f); }

    private GradientDrawable glass(int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xA91A202B);
        bg.setCornerRadius(dp(radius));
        bg.setStroke(dp(1), 0x35FFFFFF);
        return bg;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(activity);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        return v;
    }

    private void addWeather() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        card.setBackground(glass(16));
        card.setFocusable(false);

        TextView heading = text("BAPUPURA  ·  WEATHER", 11, 0xBFFFFFFF, true);
        weatherText = text("Loading local weather…", 16, Color.WHITE, false);
        weatherText.setPadding(0, dp(8), 0, 0);
        card.addView(heading);
        card.addView(weatherText);

        weatherCard = card;
        card.setOnLongClickListener(v -> { showSizeDialog(card, "Weather", "weather_width", "weather_height"); return true; });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                activity.getSharedPreferences(PREFS, 0).getInt("weather_width", dp(260)),
                activity.getSharedPreferences(PREFS, 0).getInt("weather_height", dp(116)),
                Gravity.TOP | Gravity.LEFT);
        p.leftMargin = dp(60);
        p.topMargin = dp(168);
        root.addView(card, p);
    }

    private void addNotes() {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(15), dp(18), dp(15));
        card.setBackground(glass(18));
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setClickable(true);
        card.setContentDescription("Daily ideas and notes. Press OK to edit. Long press OK for note history.");

        TextView heading = text("✦  MY DAILY IDEAS", 12, 0xD9FFFFFF, true);
        noteText = text("Tap to write today's idea", 17, Color.WHITE, false);
        noteText.setPadding(0, dp(12), 0, dp(12));
        TextView footer = text("OK  ·  EDIT     LONG OK  ·  HISTORY", 10, 0x99FFFFFF, true);
        card.addView(heading);
        card.addView(noteText);
        card.addView(footer);

        card.setOnClickListener(v -> editToday());
        card.setOnLongClickListener(v -> { showHistory(); return true; });
        card.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != android.view.KeyEvent.ACTION_DOWN) return false;
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() > 0) { showHistory(); return true; }
                editToday();
                return true;
            }
            return false;
        });

        noteCard = card;
        card.setOnLongClickListener(v -> { showSizeDialog(card, "Daily Ideas", "notes_width", "notes_height"); return true; });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                activity.getSharedPreferences(PREFS, 0).getInt("notes_width", dp(292)),
                activity.getSharedPreferences(PREFS, 0).getInt("notes_height", dp(112)),
                Gravity.TOP | Gravity.RIGHT);
        p.rightMargin = dp(60);
        p.topMargin = dp(158);
        root.addView(card, p);
        refreshNote();
    }


    /** Hold OK on either dashboard card to adjust its width and height independently. */
    private void showSizeDialog(View card, String title, String widthKey, String heightKey) {
        android.content.SharedPreferences prefs = activity.getSharedPreferences(PREFS, 0);
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(8), dp(20), dp(4));
        int defaultWidth = widthKey.equals("weather_width") ? dp(260) : dp(292);
        int defaultHeight = widthKey.equals("weather_width") ? dp(116) : dp(112);
        TextView widthLabel = text("Width", 14, Color.WHITE, true);
        SeekBar width = new SeekBar(activity);
        width.setMax(340);
        width.setProgress(Math.max(0, Math.min(340, (prefs.getInt(widthKey, defaultWidth) / Math.max(1, (int)d)) - 180)));
        TextView heightLabel = text("Height", 14, Color.WHITE, true);
        SeekBar height = new SeekBar(activity);
        height.setMax(260);
        height.setProgress(Math.max(0, Math.min(260, (prefs.getInt(heightKey, defaultHeight) / Math.max(1, (int)d)) - 100)));
        panel.addView(widthLabel);
        panel.addView(width);
        panel.addView(heightLabel);
        panel.addView(height);
        new AlertDialog.Builder(activity).setTitle(title + " card size").setView(panel)
                .setPositiveButton("Save", (dialog, which) -> {
                    int w = dp(180 + width.getProgress());
                    int h = dp(100 + height.getProgress());
                    prefs.edit().putInt(widthKey, w).putInt(heightKey, h).apply();
                    ViewGroup.LayoutParams lp = card.getLayoutParams();
                    lp.width = w;
                    lp.height = h;
                    card.setLayoutParams(lp);
                })
                .setNeutralButton("History", widthKey.equals("notes_width") ? (dialog, which) -> showHistory() : null)
                .setNegativeButton("Cancel", null).show();
    }

    private String todayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private String todayLabel() {
        return new SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(new Date());
    }

    private void refreshNote() {
        String note = activity.getSharedPreferences(PREFS, 0).getString(todayKey(), "");
        noteText.setText(note.isEmpty() ? "Tap to write today's idea" : note);
    }

    private void editToday() {
        EditText input = new EditText(activity);
        input.setText(activity.getSharedPreferences(PREFS, 0).getString(todayKey(), ""));
        input.setHint("Write your idea or reminder…");
        input.setTextSize(18);
        input.setMinLines(3);
        input.setMaxLines(7);
        input.setGravity(Gravity.TOP | Gravity.LEFT);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int pad = dp(14);
        input.setPadding(pad, pad, pad, pad);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("My idea · " + todayLabel())
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    String value = input.getText().toString().trim();
                    activity.getSharedPreferences(PREFS, 0).edit().putString(todayKey(), value).apply();
                    refreshNote();
                })
                .setNeutralButton("History", (d, w) -> showHistory())
                .setNegativeButton("Cancel", null)
                .create();
        dialog.getWindow();
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private void showHistory() {
        Map<String, ?> all = activity.getSharedPreferences(PREFS, 0).getAll();
        ArrayList<String> dates = new ArrayList<>();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (e.getValue() instanceof String && !((String) e.getValue()).trim().isEmpty()) dates.add(e.getKey());
        }
        Collections.sort(dates, Collections.reverseOrder());
        if (dates.isEmpty()) {
            Toast.makeText(activity, "No saved ideas yet", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[dates.size()];
        for (int i = 0; i < dates.size(); i++) {
            try {
                Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dates.get(i));
                labels[i] = new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(date);
            } catch (Exception e) { labels[i] = dates.get(i); }
        }
        new AlertDialog.Builder(activity).setTitle("Idea history")
                .setItems(labels, (dialog, which) -> {
                    String key = dates.get(which);
                    String value = activity.getSharedPreferences(PREFS, 0).getString(key, "");
                    new AlertDialog.Builder(activity).setTitle(labels[which]).setMessage(value)
                            .setPositiveButton("Close", null)
                            .setNeutralButton("Edit", (d, w) -> editDate(key, labels[which], value)).show();
                }).setNegativeButton("Close", null).show();
    }

    private void editDate(String key, String label, String previous) {
        EditText input = new EditText(activity);
        input.setText(previous);
        input.setMinLines(3);
        input.setMaxLines(7);
        input.setGravity(Gravity.TOP | Gravity.LEFT);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        new AlertDialog.Builder(activity).setTitle("Edit · " + label).setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    activity.getSharedPreferences(PREFS, 0).edit().putString(key, input.getText().toString().trim()).apply();
                    refreshNote();
                }).setNegativeButton("Cancel", null).show();
    }

    private void refreshWeather() {
        Thread worker = new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                String endpoint = "https://api.open-meteo.com/v1/forecast?latitude=" + LAT
                        + "&longitude=" + LON
                        + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
                        + "&daily=temperature_2m_max,temperature_2m_min&timezone=Asia%2FKolkata";
                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                connection.setRequestMethod("GET");
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
                JSONObject json = new JSONObject(body.toString());
                JSONObject current = json.getJSONObject("current");
                JSONObject daily = json.getJSONObject("daily");
                int code = current.optInt("weather_code", 0);
                String condition = condition(code);
                String summary = String.format(Locale.getDefault(), "%s  %.0f°  ·  Feels %.0f°\n%s  ·  H %d%%  ·  Wind %.0f km/h\nToday  ↑ %.0f°   ↓ %.0f°",
                        symbol(code), current.optDouble("temperature_2m"), current.optDouble("apparent_temperature"),
                        condition, current.optInt("relative_humidity_2m"), current.optDouble("wind_speed_10m"),
                        daily.getJSONArray("temperature_2m_max").optDouble(0), daily.getJSONArray("temperature_2m_min").optDouble(0));
                activity.runOnUiThread(() -> weatherText.setText(summary));
            } catch (Exception e) {
                activity.runOnUiThread(() -> weatherText.setText("Weather unavailable\nCheck the TV's internet connection"));
            } finally {
                if (connection != null) connection.disconnect();
            }
        }, "home-weather");
        worker.setDaemon(true);
        worker.start();
    }

    private static String condition(int code) {
        if (code == 0) return "Clear sky";
        if (code <= 3) return "Partly cloudy";
        if (code <= 48) return "Foggy";
        if (code <= 57) return "Drizzle";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Showers";
        if (code <= 86) return "Snow showers";
        if (code <= 99) return "Thunderstorm";
        return "Weather";
    }

    private static String symbol(int code) {
        if (code == 0) return "☀";
        if (code <= 3) return "⛅";
        if (code <= 48) return "☁";
        if (code <= 67 || code <= 82) return "🌧";
        if (code <= 77 || code <= 86) return "❄";
        return "⛈";
    }
}
