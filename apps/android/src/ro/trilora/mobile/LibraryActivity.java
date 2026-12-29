package ro.trilora.mobile;

import android.content.Intent;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Native browser for the expanded music genres and video/image categories. */
public class LibraryActivity extends ExpansionBaseActivity {
    private String kind = "music";
    private String selectedSlug = "";
    private String selectedSub = "";
    private LinearLayout subRow;
    private LinearLayout listBox;

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String k = getIntent().getStringExtra("kind");
        if ("video".equals(k) || "image".equals(k) || "music".equals(k)) kind = k;
        String title = "music".equals(kind) ? tr("Music genres", "Genuri muzicale")
            : ("video".equals(kind) ? tr("Video categories", "Categorii video") : tr("Image categories", "Categorii imagini"));
        setupPage(title, true);
        subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        render();
        refreshBootstrap(new Runnable() {
            public void run() {
                render();
            }
        });
    }

    private void render() {
        content.removeAllViews();
        List<JSONObject> cats = "music".equals(kind) ? AppData.activeGenres() : AppData.categoriesFor(kind);
        content.addView(muted("music".equals(kind)
            ? tr(cats.size() + " genres from TRILORA. Tap a genre to see its tracks.", cats.size() + " genuri TRILORA. Atinge un gen pentru piese.")
            : tr(cats.size() + " categories. Tap one to see its uploads.", cats.size() + " categorii. Atinge una pentru încărcări.")));

        // "All" chip plus a grid-like list of category chips.
        LinearLayout allRow = row();
        TextView all = chip(tr("All", "Toate"), selectedSlug.length() == 0);
        all.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                selectedSlug = "";
                selectedSub = "";
                render();
            }
        });
        allRow.addView(all);
        content.addView(allRow);

        for (int i = 0; i < cats.size(); i++) {
            final JSONObject c = cats.get(i);
            final String slug = Ui.s(c, "slug");
            String name = Ui.L(c.optJSONObject("name"), this);
            if (name.length() == 0) name = slug;
            int count = countMedia(slug, "");
            TextView t = action((selectedSlug.equals(slug) ? "● " : "○ ") + name + "  (" + count + ")");
            t.setTextColor(selectedSlug.equals(slug) ? Color.parseColor("#ffd166") : Color.parseColor("#8fe39b"));
            t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectedSlug = slug;
                    selectedSub = "";
                    render();
                }
            });
            content.addView(t);
        }

        if (selectedSlug.length() > 0 && !"music".equals(kind)) {
            JSONObject cat = findCategory(selectedSlug);
            JSONArray subs = cat == null ? new JSONArray() : Ui.arr(cat, "subcategories");
            subRow.removeAllViews();
            subRow.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
            TextView allSub = chip(tr("All", "Toate"), selectedSub.length() == 0);
            allSub.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectedSub = "";
                    render();
                }
            });
            subRow.addView(allSub);
            for (int i = 0; i < subs.length(); i++) {
                JSONObject sc = subs.optJSONObject(i);
                if (sc == null) continue;
                final String sslug = Ui.s(sc, "slug");
                String sname = Ui.L(sc.optJSONObject("name"), this);
                if (sname.length() == 0) sname = sslug;
                TextView st = chip(sname, selectedSub.equals(sslug));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = Ui.dp(this, 6);
                st.setLayoutParams(lp);
                st.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        selectedSub = sslug;
                        render();
                    }
                });
                subRow.addView(st);
            }
            android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
            hsv.addView(subRow);
            content.addView(hsv);
        }

        listBox.removeAllViews();
        final List<JSONObject> media = filtered();
        content.addView(heading(selectedSlug.length() == 0
            ? tr("All media", "Toate elementele")
            : tr("Selected", "Selectat") + " · " + media.size()));
        if (media.isEmpty()) {
            content.addView(body(tr("No media in this selection yet.", "Niciun element în această selecție.")));
        }
        for (int i = 0; i < media.size(); i++) {
            final JSONObject m = media.get(i);
            LinearLayout c = card();
            TextView title = heading(Ui.L(m.optJSONObject("title"), this));
            title.setTextSize(14);
            title.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(title);
            JSONObject owner = AppData.findUser(Ui.s(m, "userId"));
            String meta = Ui.typeLabel(this, Ui.s(m, "type")) + " · " + (owner == null ? "TRILORA" : Ui.s(owner, "name"));
            int d = m.optInt("duration", 0);
            if (d > 0) meta += " · " + Ui.clock(d);
            meta += " · " + Ui.number(m.optInt("views", 0), this) + " " + tr("views", "vizualizări");
            c.addView(muted(meta));
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(LibraryActivity.this, MediaDetailActivity.class);
                    i.putExtra("mediaId", Ui.s(m, "id"));
                    startActivity(i);
                }
            });
            content.addView(c);
        }
        content.addView(listBox);
    }

    private JSONObject findCategory(String slug) {
        List<JSONObject> cats = AppData.categoriesFor(kind);
        for (int i = 0; i < cats.size(); i++) {
            if (slug.equals(Ui.s(cats.get(i), "slug"))) return cats.get(i);
        }
        return null;
    }

    private int countMedia(String slug, String sub) {
        int n = 0;
        JSONArray a = AppData.media();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m == null || !kind.equals(Ui.s(m, "type"))) continue;
            if (!slug.equals(Ui.s(m, "category"))) continue;
            if (sub.length() > 0 && !sub.equals(Ui.s(m, "subcategory"))) continue;
            n++;
        }
        return n;
    }

    private List<JSONObject> filtered() {
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONArray a = AppData.media();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m == null || !kind.equals(Ui.s(m, "type"))) continue;
            if (selectedSlug.length() > 0 && !selectedSlug.equals(Ui.s(m, "category"))) continue;
            if (selectedSub.length() > 0 && !selectedSub.equals(Ui.s(m, "subcategory"))) continue;
            out.add(m);
        }
        return out;
    }
}
