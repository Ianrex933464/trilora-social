package ro.trilora.mobile;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Native playlist detail: follow, edit, delete, settings, ordered item list and removal. */
public class PlaylistDetailActivity extends ExpansionBaseActivity {
    private String playlistId = "";
    private boolean firstResume = true;

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        playlistId = getIntent().getStringExtra("playlistId");
        setupPage(tr("Playlist", "Playlist"), true);
        render();
        refreshBootstrap(new Runnable() {
            public void run() {
                render();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        refreshBootstrap(new Runnable() {
            public void run() {
                render();
            }
        });
    }

    private boolean isOwner(JSONObject p) {
        return p != null && AppData.currentUserId != null && AppData.currentUserId.equals(Ui.s(p, "userId"));
    }

    private void render() {
        content.removeAllViews();
        final JSONObject p = AppData.findPlaylist(playlistId);
        if (p == null) {
            content.addView(heading(tr("Playlist not found", "Playlistul nu a fost găsit")));
            content.addView(body(tr("It may be private, deleted, or removed by its owner.", "Poate fi privat, șters sau ascuns de proprietar.")));
            content.addView(muted(tr("Note: private playlists are visible only to the owner.", "Notă: playlisturile private sunt vizibile doar proprietarului.")));
            return;
        }
        boolean owner = isOwner(p);
        boolean isPublic = "public".equals(Ui.s(p, "visibility"));
        String kind = Ui.s(p, "kind");
        JSONObject u = AppData.findUser(Ui.s(p, "userId"));
        List<JSONObject> media = AppData.mediaForPlaylist(p);
        JSONObject setting = settingFor(playlistId);

        LinearLayout head = card();
        TextView title = heading(Ui.s(p, "title"));
        title.setTextSize(18);
        title.setPadding(0, 0, 0, Ui.dp(this, 2));
        head.addView(title);
        head.addView(muted((("video".equals(kind)) ? "🎬 Video" : ("image".equals(kind) ? "🖼️ " + tr("Images", "Imagini") : "🎵 " + tr("Music", "Muzică")))
            + " · " + (isPublic ? tr("PUBLIC", "PUBLIC") : tr("PRIVATE", "PRIVAT"))));
        if (Ui.s(p, "description").length() > 0) head.addView(body(Ui.s(p, "description")));
        head.addView(muted(tr("by ", "de ") + (u == null ? "TRILORA" : Ui.s(u, "name")) + " · " + media.size() + " " + tr("items", "elemente") + " · " + p.optInt("followerCount", 0) + " " + tr("followers", "urmăritori")));
        if (owner) head.addView(muted(tr("You own this playlist.", "Ești proprietarul acestui playlist.")));
        else if (p.optBoolean("isFollowing", false)) head.addView(muted(tr("You follow this playlist.", "Urmărești acest playlist.")));
        content.addView(head);

        LinearLayout actions = row();
        LinearLayout actions2 = row();
        if (!owner) {
            TextView follow = chip(p.optBoolean("isFollowing", false) ? "✓ " + tr("Following", "Urmărești") : "+ " + tr("Follow", "Urmărește"), !p.optBoolean("isFollowing", false));
            follow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (AppData.currentUser == null) {
                        toast(R.string.menu_not_signed_in);
                        goAuth();
                        return;
                    }
                    runTask(new Task() {
                        public JSONObject run() throws Exception {
                            return Api.togglePlaylistFollow(PlaylistDetailActivity.this, playlistId);
                        }
                    }, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error != null) return;
                            render();
                        }
                    });
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            actions.addView(follow, lp);
        }
        if (owner) {
            TextView edit = chip(tr("Edit", "Editează"), false);
            edit.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openEdit(p);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dp(this, 8);
            actions.addView(edit, lp);

            TextView shuffleBtn = chip(tr("Shuffle setting", "Setare aleatoriu") + (setting != null && setting.optBoolean("shuffleEnabled", false) ? " ✓" : ""), setting != null && setting.optBoolean("shuffleEnabled", false));
            shuffleBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    JSONObject s = settingFor(playlistId);
                    boolean next = s == null || !s.optBoolean("shuffleEnabled", false);
                    runTask(new Task() {
                        public JSONObject run() throws Exception {
                            return Api.setPlaylistSettings(PlaylistDetailActivity.this, playlistId, Boolean.valueOf(next), null);
                        }
                    }, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error != null) return;
                            render();
                        }
                    });
                }
            });
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp2.rightMargin = Ui.dp(this, 8);
            actions.addView(shuffleBtn, lp2);

            TextView del = chip(tr("Delete", "Șterge"), false);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    confirmDelete(p);
                }
            });
            actions2.addView(del);
        }
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ap.topMargin = Ui.dp(this, 4);
        ap.bottomMargin = Ui.dp(this, 4);
        content.addView(actions, ap);
        if (owner) content.addView(actions2);

        if ("music".equals(kind) && !media.isEmpty()) {
            TextView openFirst = action("▶ " + tr("Open first track", "Deschide prima piesă"));
            openFirst.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openMedia(Ui.s(media.get(0), "id"));
                }
            });
            content.addView(openFirst);
        }

        content.addView(heading(tr("Items", "Elemente") + " (" + media.size() + ")"));
        if (media.isEmpty()) {
            LinearLayout c = card();
            c.addView(body(tr("This playlist is empty.", "Acest playlist este gol.")));
            c.addView(muted(tr("Open any matching media item and use Add to playlist.", "Deschide un element potrivit și folosește Adaugă în playlist.")));
            content.addView(c);
            return;
        }
        for (int i = 0; i < media.size(); i++) {
            final int pos = i;
            final JSONObject m = media.get(i);
            LinearLayout c = card();
            TextView t = heading((i + 1) + ". " + Ui.L(m.optJSONObject("title"), this));
            t.setTextSize(14);
            t.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(t);
            JSONObject mo = AppData.findUser(Ui.s(m, "userId"));
            int d = m.optInt("duration", 0);
            c.addView(muted((mo == null ? "TRILORA" : Ui.s(mo, "name")) + (d > 0 ? " · " + Ui.clock(d) : "") + " · " + Ui.number(m.optInt("views", 0), this) + " " + tr("views", "vizualizări")));
            if (owner) {
                LinearLayout tools = row();
                TextView up = chip("↑", false);
                TextView down = chip("↓", false);
                TextView remove = chip("✕ " + tr("Remove", "Scoate"), false);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                tl.rightMargin = Ui.dp(this, 6);
                tl.topMargin = Ui.dp(this, 6);
                tools.addView(up, tl);
                tools.addView(down, tl);
                tools.addView(remove, tl);
                up.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (pos > 0) move(media, pos, pos - 1);
                    }
                });
                down.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (pos < media.size() - 1) move(media, pos, pos + 1);
                    }
                });
                remove.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        runTask(new Task() {
                            public JSONObject run() throws Exception {
                                return Api.playlistRemoveItem(PlaylistDetailActivity.this, playlistId, Ui.s(m, "id"));
                            }
                        }, new Callback() {
                            public void done(JSONObject payload, String error) {
                                if (error != null) return;
                                toast(tr("Removed from playlist.", "Scos din playlist."));
                                render();
                            }
                        });
                    }
                });
                c.addView(tools);
            }
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openMedia(Ui.s(m, "id"));
                }
            });
            content.addView(c);
        }
    }

    private JSONObject settingFor(String id) {
        JSONArray a = AppData.playlistSettings();
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.optJSONObject(i);
            if (s != null && id != null && id.equals(Ui.s(s, "playlistId"))) return s;
        }
        return null;
    }

    private void openEdit(final JSONObject p) {
        PlaylistDialogs.showForm(this, p, null, new PlaylistDialogs.OnSubmit() {
            public void submit(String kind, String title, String desc, String visibility, String cover) {
                if (title.length() == 0) {
                    toast(tr("Write a playlist name first.", "Scrie mai întâi un nume pentru playlist."));
                    return;
                }
                runTask(new Task() {
                    public JSONObject run() throws Exception {
                        return Api.updatePlaylist(PlaylistDetailActivity.this, playlistId, title, desc, visibility, cover);
                    }
                }, new Callback() {
                    public void done(JSONObject payload, String error) {
                        if (error != null) return;
                        toast(tr("Playlist updated.", "Playlist actualizat."));
                        render();
                    }
                });
            }
        });
    }

    private void confirmDelete(final JSONObject p) {
        new AlertDialog.Builder(this)
            .setTitle(tr("Delete playlist?", "Ștergi playlistul?"))
            .setMessage(tr("Delete “" + Ui.s(p, "title") + "” and its item list? Uploaded media stays on TRILORA.", "Ștergi „" + Ui.s(p, "title") + "” și lista ei? Fișierele încărcate rămân pe TRILORA."))
            .setPositiveButton(tr("Delete", "Șterge"), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    runTask(new Task() {
                        public JSONObject run() throws Exception {
                            return Api.deletePlaylist(PlaylistDetailActivity.this, playlistId);
                        }
                    }, new Callback() {
                        public void done(JSONObject payload, String error) {
                            if (error != null) return;
                            toast(tr("Playlist deleted.", "Playlist șters."));
                            finish();
                        }
                    });
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void move(List<JSONObject> media, int from, int to) {
        final List<String> ids = new ArrayList<String>();
        for (int i = 0; i < media.size(); i++) ids.add(Ui.s(media.get(i), "id"));
        String moved = ids.remove(from);
        ids.add(to, moved);
        final JSONArray arr = new JSONArray();
        for (int i = 0; i < ids.size(); i++) arr.put(ids.get(i));
        runTask(new Task() {
            public JSONObject run() throws Exception {
                return Api.playlistReorder(PlaylistDetailActivity.this, playlistId, arr);
            }
        }, new Callback() {
            public void done(JSONObject payload, String error) {
                if (error != null) return;
                render();
            }
        });
    }

    private void openMedia(String id) {
        Intent i = new Intent(this, MediaDetailActivity.class);
        i.putExtra("mediaId", id);
        startActivity(i);
    }
}
