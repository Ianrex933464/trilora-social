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
import org.json.JSONObject;

/** Native playlist browsing and creation for public, own and followed playlists. */
public class PlaylistsActivity extends ExpansionBaseActivity {
    private String userIdFilter = "";
    private String kindFilter = "all";
    private String scope = "all";
    private boolean firstResume = true;

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String uid = getIntent().getStringExtra("userId");
        if (uid != null) userIdFilter = uid;
        boolean ownProfile = userIdFilter.length() == 0 || (AppData.currentUserId != null && userIdFilter.equals(AppData.currentUserId));
        setupPage(ownProfile ? tr("Playlists", "Playlisturi") : tr("Member playlists", "Playlisturi membru"), true);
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

    private void render() {
        content.removeAllViews();
        LinearLayout bar = row();
        if (userIdFilter.length() == 0 || (AppData.currentUserId != null && userIdFilter.equals(AppData.currentUserId))) {
            TextView create = action("+ " + tr("New playlist", "Playlist nou"));
            create.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (AppData.currentUser == null) {
                        toast(R.string.menu_not_signed_in);
                        goAuth();
                        return;
                    }
                    openCreate();
                }
            });
            bar.addView(create);
        }
        TextView kindBtn = chip(tr("Type", "Tip") + ": " + kindLabel(kindFilter), false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 6);
        kindBtn.setLayoutParams(lp);
        kindBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                chooseKind();
            }
        });
        bar.addView(kindBtn);
        TextView scopeBtn = chip(tr("Show", "Afișează") + ": " + scopeLabel(scope), false);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp2.leftMargin = Ui.dp(this, 6);
        scopeBtn.setLayoutParams(lp2);
        scopeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                chooseScope();
            }
        });
        bar.addView(scopeBtn);
        content.addView(bar);

        List<JSONObject> list = filtered();
        content.addView(muted(list.size() + " " + tr("playlists", "playlisturi") + " · " + tr("private lists are visible only to their owner.", "listele private sunt vizibile doar proprietarului.")));
        if (list.isEmpty()) {
            LinearLayout c = card();
            c.addView(body(tr("No playlists here yet.", "Încă nu există playlisturi aici.")));
            c.addView(muted(tr("Open any media item and choose Add to playlist, or create a new playlist above.", "Deschide un element și alege Adaugă în playlist sau creează un playlist nou mai sus.")));
            content.addView(c);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            final JSONObject p = list.get(i);
            LinearLayout c = card();
            String kind = Ui.s(p, "kind");
            String vis = "public".equals(Ui.s(p, "visibility")) ? tr("Public", "Public") : tr("Private", "Privat");
            TextView title = heading(kindIcon(kind) + "  " + Ui.s(p, "title"));
            title.setTextSize(15);
            title.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(title);
            JSONObject owner = AppData.findUser(Ui.s(p, "userId"));
            int items = Ui.arr(p, "items").length();
            String meta = kindLabel(kind) + " · " + vis + " · " + items + " " + tr("items", "elemente") + " · " + p.optInt("followerCount", 0) + " " + tr("followers", "urmăritori");
            c.addView(muted(meta));
            if (Ui.s(p, "description").length() > 0) c.addView(body(Ui.s(p, "description")));
            c.addView(muted(tr("by ", "de ") + (owner == null ? "TRILORA" : Ui.s(owner, "name")) + (p.optBoolean("isFollowing", false) ? " · " + tr("Following", "Urmărești") : "")));
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openDetail(Ui.s(p, "id"));
                }
            });
            content.addView(c);
        }
    }

    private List<JSONObject> filtered() {
        List<JSONObject> out = new ArrayList<JSONObject>();
        boolean ownProfile = userIdFilter.length() == 0 || (AppData.currentUserId != null && userIdFilter.equals(AppData.currentUserId));
        if (!ownProfile) {
            // Public lists by that member only.
            List<JSONObject> mine = AppData.playlistsByUser(userIdFilter);
            for (int i = 0; i < mine.size(); i++) {
                JSONObject p = mine.get(i);
                if ("public".equals(Ui.s(p, "visibility"))) out.add(p);
            }
            return out;
        }
        for (int i = 0; i < AppData.playlists().length(); i++) {
            JSONObject p = AppData.playlists().optJSONObject(i);
            if (p == null) continue;
            if (!"all".equals(kindFilter) && !kindFilter.equals(Ui.s(p, "kind"))) continue;
            if ("mine".equals(scope) && (AppData.currentUserId == null || !AppData.currentUserId.equals(Ui.s(p, "userId")))) continue;
            if ("following".equals(scope) && !p.optBoolean("isFollowing", false)) continue;
            out.add(p);
        }
        return out;
    }

    private String kindLabel(String kind) {
        if ("video".equals(kind)) return "Video";
        if ("image".equals(kind)) return tr("Images", "Imagini");
        if ("music".equals(kind)) return tr("Music", "Muzică");
        return tr("All", "Toate");
    }

    private String kindIcon(String kind) {
        if ("video".equals(kind)) return "🎬";
        if ("image".equals(kind)) return "🖼️";
        return "🎵";
    }

    private String scopeLabel(String s) {
        if ("mine".equals(s)) return tr("My playlists", "Ale mele");
        if ("following".equals(s)) return tr("Following", "Urmărite");
        return tr("All", "Toate");
    }

    private void chooseKind() {
        final String[] values = {"all", "music", "video", "image"};
        String[] labels = {tr("All types", "Toate tipurile"), tr("Music", "Muzică"), "Video", tr("Images", "Imagini")};
        new AlertDialog.Builder(this)
            .setTitle(tr("Playlist type", "Tip playlist"))
            .setItems(labels, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    kindFilter = values[which];
                    render();
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void chooseScope() {
        final String[] values = {"all", "mine", "following"};
        String[] labels = {tr("All playlists", "Toate playlisturile"), tr("My playlists", "Playlisturile mele"), tr("Following", "Urmărite")};
        new AlertDialog.Builder(this)
            .setTitle(tr("Show", "Afișează"))
            .setItems(labels, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    scope = values[which];
                    render();
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void openCreate() {
        PlaylistDialogs.showForm(this, null, null, new PlaylistDialogs.OnSubmit() {
            public void submit(final String kind, String title, String desc, String visibility, String cover) {
                if (title.length() == 0) {
                    toast(tr("Write a playlist name first.", "Scrie mai întâi un nume pentru playlist."));
                    return;
                }
                final List<String> before = playlistIds();
                runTask(new Task() {
                    public JSONObject run() throws Exception {
                        return Api.createPlaylist(PlaylistsActivity.this, kind, title, desc, visibility, cover);
                    }
                }, new Callback() {
                    public void done(JSONObject payload, String error) {
                        if (error != null) return;
                        toast(tr("Playlist created.", "Playlist creat."));
                        render();
                        List<String> after = playlistIds();
                        for (int i = 0; i < after.size(); i++) {
                            if (!before.contains(after.get(i))) {
                                openDetail(after.get(i));
                                break;
                            }
                        }
                    }
                });
            }
        });
    }

    private List<String> playlistIds() {
        List<String> ids = new ArrayList<String>();
        for (int i = 0; i < AppData.playlists().length(); i++) {
            JSONObject p = AppData.playlists().optJSONObject(i);
            if (p != null) ids.add(Ui.s(p, "id"));
        }
        return ids;
    }

    private void openDetail(String id) {
        Intent i = new Intent(this, PlaylistDetailActivity.class);
        i.putExtra("playlistId", id);
        startActivity(i);
    }
}
