package ro.trilora.mobile;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.AsyncTask;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;

/** Shared dark-screen building blocks for the genres, radio, playlist and admin screens. */
public abstract class ExpansionBaseActivity extends BaseActivity {
    protected LinearLayout content;
    protected LinearLayout topbarTitleRow;

    protected interface Task {
        JSONObject run() throws Exception;
    }

    protected interface Callback {
        void done(JSONObject payload, String error);
    }

    protected void setupPage(String title, boolean scrollable) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Color.parseColor("#0f1214"));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundDrawable(getResources().getDrawable(R.drawable.bg_topbar));
        bar.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 10), 0);
        outer.addView(bar, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 48)));

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextColor(Color.WHITE);
        back.setTextSize(24);
        back.setGravity(Gravity.CENTER);
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 48)));

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(18);
        heading.setTypeface(heading.getTypeface(), android.graphics.Typeface.BOLD);
        heading.setSingleLine(true);
        heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(heading, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 24));

        if (scrollable) {
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.addView(content, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
            outer.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        } else {
            outer.addView(content, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        setContentView(outer);
    }

    protected TextView heading(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(16);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        return tv;
    }

    protected TextView body(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#c9c9c9"));
        tv.setTextSize(13);
        tv.setLineSpacing(Ui.dp(this, 2), 1f);
        return tv;
    }

    protected TextView muted(String text) {
        TextView tv = body(text);
        tv.setTextColor(Color.parseColor("#8e8e8e"));
        tv.setTextSize(11);
        return tv;
    }

    protected LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#1a1d22"));
        g.setCornerRadius(Ui.dp(this, 8));
        g.setStroke(Ui.dp(this, 1), Color.parseColor("#2a2f37"));
        box.setBackgroundDrawable(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 8);
        box.setLayoutParams(lp);
        return box;
    }

    protected LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    protected TextView chip(String label, boolean active) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setPadding(Ui.dp(this, 12), Ui.dp(this, 7), Ui.dp(this, 12), Ui.dp(this, 7));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(this, 16));
        g.setColor(active ? Color.parseColor("#2e7d32") : Color.parseColor("#242a31"));
        g.setStroke(Ui.dp(this, 1), active ? Color.parseColor("#7bd88f") : Color.parseColor("#3a424c"));
        tv.setBackgroundDrawable(g);
        tv.setTextColor(Color.WHITE);
        tv.setClickable(true);
        return tv;
    }

    protected Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(Ui.dp(this, 6));
        g.setColor(Color.parseColor("#2e7d32"));
        b.setBackgroundDrawable(g);
        b.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        b.setMinimumHeight(0);
        b.setMinimumWidth(0);
        return b;
    }

    protected Button smallButton(String label) {
        Button b = button(label);
        b.setTextSize(11);
        b.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
        return b;
    }

    protected TextView action(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#8fe39b"));
        tv.setTextSize(12);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        tv.setClickable(true);
        return tv;
    }

    protected EditText input(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value == null ? "" : value);
        et.setTextColor(Color.parseColor("#f1f1f1"));
        et.setHintTextColor(Color.parseColor("#888888"));
        et.setTextSize(13);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setMinHeight(Ui.dp(this, 40));
        et.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#15191d"));
        g.setCornerRadius(Ui.dp(this, 6));
        g.setStroke(Ui.dp(this, 1), Color.parseColor("#323a44"));
        et.setBackgroundDrawable(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        et.setLayoutParams(lp);
        return et;
    }

    protected EditText inputNumber(String hint, String value) {
        EditText et = input(hint, value);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        return et;
    }

    protected String valueOf(EditText et) {
        return et.getText().toString().trim();
    }

    protected int intOf(EditText et, int fallback) {
        try {
            return Integer.parseInt(valueOf(et));
        } catch (Exception e) {
            return fallback;
        }
    }

    protected void runTask(final Task task, final Callback cb) {
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    return new Object[]{task.run(), null};
                } catch (Exception e) {
                    String msg = e.getMessage();
                    if (msg == null || msg.length() == 0) msg = tr("Action failed.", "Acțiunea a eșuat.");
                    return new Object[]{null, msg};
                }
            }

            protected void onPostExecute(Object[] result) {
                if (isFinishing()) return;
                if (result[1] != null) {
                    toast(String.valueOf(result[1]));
                    cb.done(null, String.valueOf(result[1]));
                    return;
                }
                JSONObject payload = (JSONObject) result[0];
                if (payload != null) AppData.apply(payload, ExpansionBaseActivity.this);
                cb.done(payload, null);
            }
        }.execute();
    }

    protected void refreshBootstrap(final Runnable after) {
        new AsyncTask<Void, Void, JSONObject>() {
            protected JSONObject doInBackground(Void... params) {
                try {
                    return Api.get(ExpansionBaseActivity.this, "/bootstrap");
                } catch (Exception e) {
                    return null;
                }
            }

            protected void onPostExecute(JSONObject res) {
                if (isFinishing()) return;
                if (res != null) AppData.apply(res, ExpansionBaseActivity.this);
                if (after != null) after.run();
            }
        }.execute();
    }
}
