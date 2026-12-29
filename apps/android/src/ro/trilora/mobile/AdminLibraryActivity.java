package ro.trilora.mobile;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

/** Admin library tools: music genres, radio stations and station tracks. */
public class AdminLibraryActivity extends ExpansionBaseActivity {
    private String mode = "genres";
    private String stationId = "";

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!AppData.isAdmin()) {
            toast(tr("Admin access required.", "Este necesar accesul de administrator."));
            finish();
            return;
        }
        setupPage(tr("Admin library", "Bibliotecă admin"), true);
        render();
        refreshBootstrap(new Runnable() {
            public void run() {
                render();
            }
        });
    }

    private void render() {
        if (!AppData.isAdmin()) {
            finish();
            return;
        }
        content.removeAllViews();
        LinearLayout tabs = row();
        String[] modes = {"genres", "stations"};
        String[] labels = {tr("Genres", "Genuri"), tr("Radio stations", "Stații radio")};
        for (int i = 0; i < modes.length; i++) {
            final String m = modes[i];
            TextView chip = chip(labels[i], mode.equals(m) || ("tracks".equals(mode) && "stations".equals(m)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    mode = m;
                    render();
                }
            });
            tabs.addView(chip);
        }
        content.addView(tabs);
        content.addView(muted(tr("Changes are stored in Supabase and are subject to admin RPC checks.", "Modificările sunt salvate în Supabase și verificate prin RPC-urile de admin.")));

        if ("genres".equals(mode)) renderGenres();
        else if ("stations".equals(mode)) renderStations();
        else renderTracks();
    }

    // ------------------------------------------------------------ Genres
    private void renderGenres() {
        addButtonRow("+ " + tr("Add genre", "Adaugă gen"), new View.OnClickListener() {
            public void onClick(View v) {
                genreForm(null);
            }
        });
        JSONArray a = AppData.genres();
        content.addView(heading(tr("Genres", "Genuri") + " (" + a.length() + ")"));
        for (int i = 0; i < a.length(); i++) {
            final JSONObject g = a.optJSONObject(i);
            if (g == null) continue;
            LinearLayout c = card();
            String name = Ui.L(g.optJSONObject("name"), this);
            TextView t = heading(name + (g.optBoolean("active", true) ? "" : " (" + tr("inactive", "inactiv") + ")"));
            t.setTextSize(14);
            t.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(t);
            c.addView(muted("slug: " + Ui.s(g, "slug") + " · group: " + Ui.s(g, "groupKey") + " · icon: " + Ui.s(g, "icon") + " · #" + g.optInt("sortOrder", 0)));
            String desc = Ui.L(g.optJSONObject("description"), this);
            if (desc.length() > 0) c.addView(body(desc));
            LinearLayout tools = row();
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tl.rightMargin = Ui.dp(this, 8);
            tl.topMargin = Ui.dp(this, 6);
            TextView edit = chip(tr("Edit", "Editează"), false);
            edit.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    genreForm(g);
                }
            });
            TextView del = chip(tr("Delete", "Șterge"), false);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    confirmDelete(tr("Delete genre?", "Ștergi genul?"), tr("Delete genre “" + Ui.s(g, "slug") + "”?", "Ștergi genul „" + Ui.s(g, "slug") + "”?"), new Task() {
                        public JSONObject run() throws Exception {
                            return Api.adminDeleteGenre(AdminLibraryActivity.this, Ui.s(g, "slug"));
                        }
                    });
                }
            });
            tools.addView(edit, tl);
            tools.addView(del, tl);
            c.addView(tools);
            content.addView(c);
        }
    }

    private void genreForm(final JSONObject existing) {
        LinearLayout box = dialogBox();
        final EditText slug = dialogInput(box, "Slug (e.g. synthwave)", existing == null ? "" : Ui.s(existing, "slug"));
        final EditText nameEn = dialogInput(box, "Name EN", existing == null ? "" : Ui.s(existing.optJSONObject("name"), "en"));
        final EditText nameRo = dialogInput(box, "Name RO", existing == null ? "" : Ui.s(existing.optJSONObject("name"), "ro"));
        final EditText descEn = dialogInput(box, "Description EN", existing == null ? "" : Ui.s(existing.optJSONObject("description"), "en"));
        final EditText descRo = dialogInput(box, "Description RO", existing == null ? "" : Ui.s(existing.optJSONObject("description"), "ro"));
        final EditText group = dialogInput(box, "Group key (popular, rock, electronic…)", existing == null ? "popular" : Ui.s(existing, "groupKey"));
        final EditText icon = dialogInput(box, "Icon name", existing == null ? "music" : Ui.s(existing, "icon"));
        final EditText sort = dialogInput(box, "Sort order", existing == null ? "0" : String.valueOf(existing.optInt("sortOrder", 0)));
        sort.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        final CheckBox active = new CheckBox(this);
        active.setText("Active");
        active.setChecked(existing == null || existing.optBoolean("active", true));
        box.addView(active);
        new AlertDialog.Builder(this)
            .setTitle(existing == null ? tr("Add genre", "Adaugă gen") : tr("Edit genre", "Editează gen"))
            .setView(wrapScroll(box))
            .setPositiveButton(tr("Save", "Salvează"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    final String s = valueOf(slug);
                    final String ne = valueOf(nameEn);
                    final String nr = valueOf(nameRo);
                    final String de = valueOf(descEn);
                    final String dr = valueOf(descRo);
                    final String gk = valueOf(group);
                    final String ic = valueOf(icon);
                    final int so = intOf(sort, 0);
                    final boolean ac = active.isChecked();
                    if (s.length() == 0 || ne.length() == 0) {
                        toast(tr("Slug and English name are required.", "Slug-ul și numele englez sunt obligatorii."));
                        return;
                    }
                    runTask(new Task() {
                        public JSONObject run() throws Exception {
                            return Api.adminSaveGenre(AdminLibraryActivity.this, s, ne, nr.length() == 0 ? ne : nr, de, dr.length() == 0 ? de : dr, gk.length() == 0 ? "popular" : gk, ic.length() == 0 ? "music" : ic, so, ac);
                        }
                    }, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error != null) return;
                            toast(tr("Genre saved.", "Gen salvat."));
                            render();
                        }
                    });
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    // ------------------------------------------------------------ Stations
    private void renderStations() {
        addButtonRow("+ " + tr("Add station", "Adaugă stație"), new View.OnClickListener() {
            public void onClick(View v) {
                stationForm(null);
            }
        });
        JSONArray a = AppData.radioStations();
        content.addView(heading(tr("Radio stations", "Stații radio") + " (" + a.length() + ")"));
        for (int i = 0; i < a.length(); i++) {
            final JSONObject s = a.optJSONObject(i);
            if (s == null) continue;
            LinearLayout c = card();
            String name = Ui.L(s.optJSONObject("name"), this);
            TextView t = heading(name + (s.optBoolean("active", true) ? "" : " (" + tr("inactive", "inactiv") + ")"));
            t.setTextSize(14);
            t.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(t);
            c.addView(muted("slug: " + Ui.s(s, "slug") + " · genre: " + Ui.s(s, "genreSlug") + " · " + Ui.arr(s, "tracks").length() + " " + tr("tracks", "piese")));
            LinearLayout tools = row();
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tl.rightMargin = Ui.dp(this, 8);
            tl.topMargin = Ui.dp(this, 6);
            TextView tracksBtn = chip(tr("Tracks", "Piese"), false);
            tracksBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    stationId = Ui.s(s, "id");
                    mode = "tracks";
                    render();
                }
            });
            TextView edit = chip(tr("Edit", "Editează"), false);
            edit.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    stationForm(s);
                }
            });
            TextView del = chip(tr("Delete", "Șterge"), false);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    confirmDelete(tr("Delete station?", "Ștergi stația?"), tr("Delete station “" + Ui.s(s, "slug") + "”?", "Ștergi stația „" + Ui.s(s, "slug") + "”?"), new Task() {
                        public JSONObject run() throws Exception {
                            return Api.adminDeleteStation(AdminLibraryActivity.this, Ui.s(s, "slug"));
                        }
                    });
                }
            });
            tools.addView(tracksBtn, tl);
            tools.addView(edit, tl);
            tools.addView(del, tl);
            c.addView(tools);
            content.addView(c);
        }
    }

    private void stationForm(final JSONObject existing) {
        LinearLayout box = dialogBox();
        final EditText slug = dialogInput(box, "Slug (e.g. radio-jazz)", existing == null ? "" : Ui.s(existing, "slug"));
        final EditText nameEn = dialogInput(box, "Name EN", existing == null ? "" : Ui.s(existing.optJSONObject("name"), "en"));
        final EditText nameRo = dialogInput(box, "Name RO", existing == null ? "" : Ui.s(existing.optJSONObject("name"), "ro"));
        final EditText genre = dialogInput(box, "Genre slug (optional, e.g. rock)", existing == null ? "" : Ui.s(existing, "genreSlug"));
        final EditText descEn = dialogInput(box, "Description EN", existing == null ? "" : Ui.s(existing.optJSONObject("description"), "en"));
        final EditText descRo = dialogInput(box, "Description RO", existing == null ? "" : Ui.s(existing.optJSONObject("description"), "ro"));
        final EditText art = dialogInput(box, "Artwork URL", existing == null ? "" : Ui.s(existing, "artworkUrl"));
        final EditText sort = dialogInput(box, "Sort order", existing == null ? "0" : String.valueOf(existing.optInt("sortOrder", 0)));
        sort.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        final CheckBox active = new CheckBox(this);
        active.setText("Active");
        active.setChecked(existing == null || existing.optBoolean("active", true));
        box.addView(active);
        new AlertDialog.Builder(this)
            .setTitle(existing == null ? tr("Add station", "Adaugă stație") : tr("Edit station", "Editează stația"))
            .setView(wrapScroll(box))
            .setPositiveButton(tr("Save", "Salvează"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    final String s = valueOf(slug);
                    final String ne = valueOf(nameEn);
                    final String nr = valueOf(nameRo);
                    final String gs = valueOf(genre);
                    final String de = valueOf(descEn);
                    final String dr = valueOf(descRo);
                    final String au = valueOf(art);
                    final int so = intOf(sort, 0);
                    final boolean ac = active.isChecked();
                    if (s.length() == 0 || ne.length() == 0) {
                        toast(tr("Slug and English name are required.", "Slug-ul și numele englez sunt obligatorii."));
                        return;
                    }
                    runTask(new Task() {
                        public JSONObject run() throws Exception {
                            return Api.adminSaveStation(AdminLibraryActivity.this, s, ne, nr.length() == 0 ? ne : nr, gs, de, dr.length() == 0 ? de : dr, au, so, ac);
                        }
                    }, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error != null) return;
                            toast(tr("Station saved.", "Stație salvată."));
                            render();
                        }
                    });
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    // ------------------------------------------------------------ Tracks
    private void renderTracks() {
        final JSONObject s = AppData.findStation(stationId);
        if (s == null) {
            mode = "stations";
            render();
            return;
        }
        TextView back = action("← " + tr("All stations", "Toate stațiile"));
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                mode = "stations";
                render();
            }
        });
        content.addView(back);
        content.addView(heading(Ui.L(s.optJSONObject("name"), this)));
        content.addView(muted(tr("Licensed/authorized tracks only. Seeded TRILORA uploads are added automatically; add here only audio you are allowed to broadcast.", "Doar piese licențiate/autorizate. Încărcările TRILORA apar automat; adaugă aici doar audio pe care ai dreptul să-l difuzezi.")));
        addButtonRow("+ " + tr("Add licensed track", "Adaugă piesă licențiată"), new View.OnClickListener() {
            public void onClick(View v) {
                trackForm(s);
            }
        });
        JSONArray tracks = Ui.arr(s, "tracks");
        content.addView(heading(tr("Queue", "Coadă") + " (" + tracks.length() + ")"));
        for (int i = 0; i < tracks.length(); i++) {
            final JSONObject t = tracks.optJSONObject(i);
            if (t == null) continue;
            LinearLayout c = card();
            TextView title = heading((i + 1) + ". " + Ui.s(t, "title"));
            title.setTextSize(14);
            title.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(title);
            c.addView(muted(Ui.s(t, "artist") + (Ui.s(t, "album").length() > 0 ? " · " + Ui.s(t, "album") : "") + " · " + Ui.clock(t.optInt("duration", 0)) + " · " + Ui.s(t, "source")));
            c.addView(muted("audio: " + Ui.s(t, "audioUrl")));
            LinearLayout tools = row();
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tl.topMargin = Ui.dp(this, 6);
            TextView del = chip(tr("Remove", "Scoate"), false);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    confirmDelete(tr("Remove track?", "Scoți piesa?"), tr("Remove “" + Ui.s(t, "title") + "” from this station?", "Scoți „" + Ui.s(t, "title") + "” din această stație?"), new Task() {
                        public JSONObject run() throws Exception {
                            return Api.adminRemoveRadioTrack(AdminLibraryActivity.this, Ui.s(t, "id"));
                        }
                    });
                }
            });
            tools.addView(del, tl);
            c.addView(tools);
            content.addView(c);
        }
    }

    private void trackForm(final JSONObject station) {
        LinearLayout box = dialogBox();
        final EditText title = dialogInput(box, "Title", "");
        final EditText artist = dialogInput(box, "Artist", "");
        final EditText album = dialogInput(box, "Album", "");
        final EditText artwork = dialogInput(box, "Artwork URL", "");
        final EditText audio = dialogInput(box, "Audio URL (mp3/ogg you are licensed to broadcast)", "");
        final EditText duration = dialogInput(box, "Duration in seconds (optional)", "0");
        duration.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this)
            .setTitle(tr("Add licensed track", "Adaugă piesă licențiată"))
            .setView(wrapScroll(box))
            .setPositiveButton(tr("Add", "Adaugă"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    final String ti = valueOf(title);
                    final String ar = valueOf(artist);
                    final String al = valueOf(album);
                    final String aw = valueOf(artwork);
                    final String au = valueOf(audio);
                    final int dur = intOf(duration, 0);
                    if (ti.length() == 0 || au.length() == 0) {
                        toast(tr("Title and audio URL are required.", "Titlul și URL-ul audio sunt obligatorii."));
                        return;
                    }
                    if (!au.startsWith("https://") && !au.startsWith("http://")) {
                        toast(tr("Audio URL must start with http:// or https://.", "URL-ul audio trebuie să înceapă cu http:// sau https://."));
                        return;
                    }
                    runTask(new Task() {
                        public JSONObject run() throws Exception {
                            return Api.adminAddRadioTrack(AdminLibraryActivity.this, Ui.s(station, "id"), ti, ar, al, aw, au, dur);
                        }
                    }, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error != null) return;
                            toast(tr("Track added.", "Piesă adăugată."));
                            render();
                        }
                    });
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    // ------------------------------------------------------------ Helpers
    private void addButtonRow(String label, View.OnClickListener click) {
        LinearLayout r = row();
        TextView a = action(label);
        a.setOnClickListener(click);
        r.addView(a);
        content.addView(r);
    }

    private void confirmDelete(String title, String message, final Task task) {
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(tr("Delete", "Șterge"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    runTask(task, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error == null) render();
                        }
                    });
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        box.setPadding(p, p / 2, p, 0);
        return box;
    }

    private EditText dialogInput(LinearLayout box, String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value == null ? "" : value);
        et.setSingleLine(true);
        et.setTextSize(13);
        box.addView(et);
        return et;
    }

    private ScrollView wrapScroll(LinearLayout box) {
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        return sv;
    }
}
