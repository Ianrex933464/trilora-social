package ro.trilora.mobile;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Home screen: classic green bar, Feed / Friends / Account tabs, category filter bar,
 * upload button and friends grid, all fed by the TRILORA API bootstrap payload.
 */
public class MainActivity extends BaseActivity {
    private ListView listFeed;
    private ListView listProfile;
    private GridView gridFriends;
    private LinearLayout profileContainer;
    private View profileCover;
    private TextView profileAvatar;
    private TextView profileName;
    private TextView profileUploadsCount;
    private TextView profileFollowersCount;
    private TextView profileUploadsHint;
    private LinearLayout profileMusicRow;
    private TextView profilePlaylistsBtn;
    private TextView profileMusicTitle;
    private TextView profileMusicSub;
    private TextView profileMusicButton;
    private MediaPlayer previewPlayer;
    private String previewUrl = "";
    private String previewKey = "";
    private String previewLabel = "";
    private TextView gateText;
    private TextView fab;
    private ProgressBar progress;
    private TextView tabFeed;
    private TextView tabFriends;
    private TextView tabAccount;
    private View underlineFeed;
    private View underlineFriends;
    private View underlineAccount;
    private TextView filterAll;
    private TextView filterVideo;
    private TextView filterMusic;
    private TextView filterImage;
    private FeedAdapter feedAdapter;
    private FeedAdapter profileAdapter;
    private FriendAdapter friendAdapter;

    private String currentTab = "feed";
    private String currentFilter = "all";
    private String searchQuery = "";
    private String profileUserId = null;
    private String gateAction = "";
    private boolean loading = false;
    private boolean offline = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        listFeed = (ListView) findViewById(R.id.list_feed);
        listProfile = (ListView) findViewById(R.id.list_profile);
        gridFriends = (GridView) findViewById(R.id.grid_friends);
        profileContainer = (LinearLayout) findViewById(R.id.profile_container);
        profileCover = findViewById(R.id.profile_cover);
        profileAvatar = (TextView) findViewById(R.id.profile_avatar);
        profileName = (TextView) findViewById(R.id.profile_name);
        profileUploadsCount = (TextView) findViewById(R.id.profile_uploads_count);
        profileFollowersCount = (TextView) findViewById(R.id.profile_followers_count);
        profileUploadsHint = (TextView) findViewById(R.id.profile_uploads_hint);
        profilePlaylistsBtn = (TextView) findViewById(R.id.profile_playlists_btn);
        profileMusicRow = (LinearLayout) findViewById(R.id.profile_music_row);
        profileMusicTitle = (TextView) findViewById(R.id.profile_music_title);
        profileMusicSub = (TextView) findViewById(R.id.profile_music_sub);
        profileMusicButton = (TextView) findViewById(R.id.profile_music_btn);
        gateText = (TextView) findViewById(R.id.gate_text);
        fab = (TextView) findViewById(R.id.fab);
        progress = (ProgressBar) findViewById(R.id.progress);
        tabFeed = (TextView) findViewById(R.id.tv_tab_feed);
        tabFriends = (TextView) findViewById(R.id.tv_tab_friends);
        tabAccount = (TextView) findViewById(R.id.tv_tab_account);
        underlineFeed = findViewById(R.id.underline_feed);
        underlineFriends = findViewById(R.id.underline_friends);
        underlineAccount = findViewById(R.id.underline_account);
        filterAll = (TextView) findViewById(R.id.filter_all);
        filterVideo = (TextView) findViewById(R.id.filter_video);
        filterMusic = (TextView) findViewById(R.id.filter_music);
        filterImage = (TextView) findViewById(R.id.filter_image);

        feedAdapter = new FeedAdapter(this);
        profileAdapter = new FeedAdapter(this);
        friendAdapter = new FriendAdapter(this);
        listFeed.setAdapter(feedAdapter);
        listProfile.setAdapter(profileAdapter);
        gridFriends.setAdapter(friendAdapter);

        listFeed.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                openMedia(feedAdapter.getItem(position));
            }
        });
        listProfile.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                openMedia(profileAdapter.getItem(position));
            }
        });
        gridFriends.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                profileUserId = Ui.s(friendAdapter.getItem(position), "id");
                currentTab = "profile";
                render();
            }
        });

        findViewById(R.id.tab_feed_box).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                currentTab = "feed";
                render();
            }
        });
        findViewById(R.id.tab_friends_box).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                currentTab = "friends";
                render();
            }
        });
        findViewById(R.id.tab_account_box).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (AppData.currentUser == null) {
                    goAuth();
                    return;
                }
                currentTab = "profile";
                profileUserId = null;
                render();
            }
        });
        findViewById(R.id.btn_search).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showSearchDialog();
            }
        });
        findViewById(R.id.btn_menu).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showMenu();
            }
        });
        fab.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                goUpload();
            }
        });
        gateText.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if ("auth".equals(gateAction)) goAuth();
                else if ("server".equals(gateAction)) loadData(true);
            }
        });
        filterAll.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickFilter("all");
            }
        });
        filterVideo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickFilter("video");
            }
        });
        filterMusic.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickFilter("music");
            }
        });
        filterImage.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pickFilter("image");
            }
        });

        updateTabs();
        updateFilters();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData(false);
    }

    @Override
    protected void onPause() {
        stopPreview();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }

    private void openMedia(JSONObject m) {
        if (m == null) return;
        Intent i = new Intent(this, MediaDetailActivity.class);
        i.putExtra("mediaId", Ui.s(m, "id"));
        startActivity(i);
    }

    private void pickFilter(String type) {
        currentFilter = type;
        if (!"feed".equals(currentTab)) currentTab = "feed";
        render();
    }

    private void loadData(final boolean userAsked) {
        if (loading) return;
        loading = true;
        progress.setVisibility(View.VISIBLE);
        final String before = Prefs.token(this);
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    JSONObject res = Api.get(MainActivity.this, "/bootstrap");
                    return new Object[]{res, null, Boolean.FALSE};
                } catch (Api.ApiException e) {
                    if (e.status == 401 && before.length() > 0) {
                        Prefs.setToken(MainActivity.this, "");
                        try {
                            JSONObject res = Api.get(MainActivity.this, "/bootstrap");
                            return new Object[]{res, null, Boolean.TRUE};
                        } catch (Api.ApiException e2) {
                            return new Object[]{null, e2, Boolean.FALSE};
                        }
                    }
                    return new Object[]{null, e, Boolean.FALSE};
                }
            }

            protected void onPostExecute(Object[] result) {
                if (isFinishing()) return;
                loading = false;
                progress.setVisibility(View.GONE);
                if (result[0] != null) {
                    offline = false;
                    AppData.apply((JSONObject) result[0], MainActivity.this);
                    render();
                    if (userAsked) toast(tr("TRILORA is up to date.", "TRILORA este actualizat."));
                } else {
                    offline = true;
                    if (AppData.loaded) {
                        render();
                    } else {
                        showGate(getString(R.string.server_offline) + "\n\n" + getString(R.string.gate_offline_hint), "server");
                        fab.setVisibility(View.GONE);
                    }
                    if (userAsked || !AppData.loaded) toast(R.string.server_offline);
                }
            }
        }.execute();
    }

    private void updateTabs() {
        int green = getResources().getColor(R.color.trilora_green_dark);
        int muted = getResources().getColor(R.color.text_muted);
        tabFeed.setTextColor("feed".equals(currentTab) ? green : muted);
        tabFriends.setTextColor("friends".equals(currentTab) ? green : muted);
        tabAccount.setTextColor("profile".equals(currentTab) ? green : muted);
        underlineFeed.setBackgroundColor("feed".equals(currentTab) ? getResources().getColor(R.color.trilora_green) : 0x00000000);
        underlineFriends.setBackgroundColor("friends".equals(currentTab) ? getResources().getColor(R.color.trilora_green) : 0x00000000);
        underlineAccount.setBackgroundColor("profile".equals(currentTab) ? getResources().getColor(R.color.trilora_green) : 0x00000000);
    }

    private void updateFilters() {
        int green = getResources().getColor(R.color.trilora_green_dark);
        int muted = getResources().getColor(R.color.text_mid);
        filterAll.setTextColor("all".equals(currentFilter) ? green : muted);
        filterVideo.setTextColor("video".equals(currentFilter) ? green : muted);
        filterMusic.setTextColor("music".equals(currentFilter) ? green : muted);
        filterImage.setTextColor("image".equals(currentFilter) ? green : muted);
    }

    private void showGate(String message, String action) {
        gateAction = action == null ? "" : action;
        gateText.setText(message);
        gateText.setVisibility(View.VISIBLE);
    }

    private void hideGate() {
        gateAction = "";
        gateText.setVisibility(View.GONE);
    }

    private void render() {
        updateTabs();
        updateFilters();
        listFeed.setVisibility(View.GONE);
        gridFriends.setVisibility(View.GONE);
        profileContainer.setVisibility(View.GONE);
        hideGate();
        fab.setVisibility("feed".equals(currentTab) ? View.VISIBLE : View.GONE);

        if ("feed".equals(currentTab)) {
            listFeed.setVisibility(View.VISIBLE);
            if (!AppData.loaded && offline) {
                listFeed.setVisibility(View.GONE);
                fab.setVisibility(View.GONE);
                showGate(getString(R.string.server_offline) + "\n\n" + getString(R.string.gate_offline_hint), "server");
                return;
            }
            List<JSONObject> items = AppData.filterMedia(currentFilter, searchQuery, null);
            feedAdapter.setItems(items);
            if (items.isEmpty()) {
                listFeed.setVisibility(View.GONE);
                if (searchQuery.length() > 0) showGate(getString(R.string.gate_no_results), "");
                else showGate(getString(R.string.gate_empty_feed), "");
            }
        } else if ("friends".equals(currentTab)) {
            if (AppData.currentUser == null) {
                showGate(getString(R.string.gate_friends), "auth");
                return;
            }
            gridFriends.setVisibility(View.VISIBLE);
            List<JSONObject> friends = new ArrayList<JSONObject>();
            JSONArray following = Ui.arr(AppData.currentUser, "following");
            for (int i = 0; i < following.length(); i++) {
                JSONObject u = AppData.findUser(following.optString(i, ""));
                if (u != null && !Ui.s(u, "id").equals(AppData.currentUserId)) friends.add(u);
            }
            if (friends.isEmpty()) {
                // No followed members yet: show the other members as suggestions.
                JSONArray all = AppData.users();
                for (int i = 0; i < all.length(); i++) {
                    JSONObject u = all.optJSONObject(i);
                    if (u != null && !Ui.s(u, "id").equals(AppData.currentUserId)) friends.add(u);
                }
            }
            friendAdapter.setItems(friends);
            if (friends.isEmpty()) {
                gridFriends.setVisibility(View.GONE);
                showGate(getString(R.string.gate_empty_feed), "");
            }
        } else {
            if (AppData.currentUser == null) {
                showGate(getString(R.string.gate_profile), "auth");
                return;
            }
            String uid = profileUserId;
            if (uid == null || AppData.findUser(uid) == null) uid = AppData.currentUserId;
            showProfile(uid);
        }
    }

    private void showProfile(String uid) {
        JSONObject u = AppData.findUser(uid);
        if (u == null) {
            showGate(getString(R.string.gate_profile), "auth");
            return;
        }
        profileContainer.setVisibility(View.VISIBLE);
        String name = Ui.s(u, "name");
        Ui.avatar(profileAvatar, name, Ui.s(u, "color"));
        profileName.setText(name);
        profileUploadsCount.setText(String.valueOf(AppData.countUploads(uid)));
        profileFollowersCount.setText(String.valueOf(Ui.arr(u, "followers").length()));
        profileUploadsHint.setText("@" + Ui.s(u, "username"));
        final String profileUid = uid;
        int playlistCount = AppData.playlistsByUser(uid).size();
        profilePlaylistsBtn.setText(tr("Playlists", "Playlisturi") + " · " + playlistCount + "  ▸");
        profilePlaylistsBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent pi = new Intent(MainActivity.this, PlaylistsActivity.class);
                pi.putExtra("userId", profileUid);
                startActivity(pi);
            }
        });
        GradientDrawable cover = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff2d4d5c, 0xff6b4a35, 0xff7d2c4e});
        profileCover.setBackgroundDrawable(cover);
        profileAdapter.setItems(AppData.filterMedia("all", "", uid));
        bindProfileMusic(u, uid.equals(AppData.currentUserId));
    }

    // ------------------------------------------------------- Profile music
    // Profile song: a signed-in member picks a song from Spotify or Deezer.
    // Only the public 30-second Deezer preview plays; no subscription is used.
    // The preview starts automatically when a profile is opened.
    private void bindProfileMusic(final JSONObject u, final boolean own) {
        JSONObject music = u.optJSONObject("music");
        boolean hasMusic = music != null && music.length() > 0;
        if (hasMusic || own) {
            profileMusicRow.setVisibility(View.VISIBLE);
            profileMusicTitle.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    toggleProfilePreview(u);
                }
            });
            profileMusicSub.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    toggleProfilePreview(u);
                }
            });
        } else {
            profileMusicRow.setVisibility(View.GONE);
            profileMusicTitle.setOnClickListener(null);
            profileMusicSub.setOnClickListener(null);
        }
        if (own) {
            profileMusicButton.setVisibility(View.VISIBLE);
            profileMusicButton.setText(tr("CHOOSE SONG", "ALEGE MELODIA"));
            profileMusicButton.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    showMusicDialog(u);
                }
            });
        } else {
            profileMusicButton.setVisibility(View.GONE);
            profileMusicButton.setOnClickListener(null);
        }
        if (hasMusic) {
            previewLabel = musicLabel(music);
            startProfilePreview(u);
        } else {
            stopPreview();
            if (own) {
                profileMusicTitle.setText(tr("No profile song", "Nicio melodie de profil"));
                profileMusicSub.setText(tr("Add a song from Spotify or Deezer. Free 30-second preview.", "Adaugă o piesă de pe Spotify sau Deezer. Previzualizare gratuită de 30 de secunde."));
            }
        }
    }

    private String musicLabel(JSONObject music) {
        String artist = Ui.s(music, "artist");
        String source = "spotify".equals(Ui.s(music, "source")) ? "Spotify" : "Deezer";
        return (artist.length() > 0 ? artist + " · " : "") + "30s " + source + " · " + tr("tap to play", "atinge pentru redare");
    }

    private void startProfilePreview(final JSONObject user) {
        JSONObject music = user == null ? null : user.optJSONObject("music");
        if (music == null || music.length() == 0) {
            stopPreview();
            return;
        }
        final String key = Ui.s(user, "id") + ":" + Ui.s(music, "title");
        if (previewPlayer != null && key.equals(previewKey)) {
            try {
                if (!previewPlayer.isPlaying()) {
                    previewPlayer.start();
                    updateMusicText();
                }
                return;
            } catch (Exception ignored) {
            }
        }
        releasePlayer();
        previewKey = key;
        previewUrl = "";
        profileMusicTitle.setText(Ui.s(music, "title"));
        profileMusicSub.setText(tr("Loading preview…", "Se încarcă previzualizarea…"));
        final JSONObject song = music;
        new AsyncTask<Void, Void, String>() {
            protected String doInBackground(Void... params) {
                return Api.musicPreviewUrl(MainActivity.this, song);
            }

            protected void onPostExecute(String url) {
                if (isFinishing()) return;
                if (!key.equals(previewKey)) return;
                previewUrl = url == null ? "" : url;
                if (previewUrl.length() == 0) {
                    previewKey = "";
                    profileMusicSub.setText(tr("No preview available. Try another song.", "Previzualizare indisponibilă. Încearcă altă piesă."));
                    return;
                }
                playPreview();
            }
        }.execute();
    }

    private void playPreview() {
        if (previewUrl.length() == 0) return;
        final String key = previewKey;
        try {
            releasePlayer();
            final MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDataSource(previewUrl);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer player) {
                    if (!key.equals(previewKey)) {
                        try { player.release(); } catch (Exception ignored) {}
                        return;
                    }
                    try {
                        player.start();
                        updateMusicText();
                    } catch (Exception ignored) {
                    }
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer player) {
                    try { player.release(); } catch (Exception ignored) {}
                    if (previewPlayer == mp) previewPlayer = null;
                    updateMusicText();
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer player, int what, int extra) {
                    try { player.release(); } catch (Exception ignored) {}
                    if (previewPlayer == mp) previewPlayer = null;
                    profileMusicSub.setText(tr("Could not play the preview. Tap to try again.", "Previzualizarea nu a putut fi redată. Atinge pentru a reîncerca."));
                    return true;
                }
            });
            previewPlayer = mp;
            mp.prepareAsync();
        } catch (Exception e) {
            previewPlayer = null;
            profileMusicSub.setText(tr("Could not play the preview. Tap to try again.", "Previzualizarea nu a putut fi redată. Atinge pentru a reîncerca."));
        }
    }

    private void updateMusicText() {
        boolean playing = false;
        try { playing = previewPlayer != null && previewPlayer.isPlaying(); } catch (Exception ignored) {}
        profileMusicSub.setText(previewLabel + (playing ? tr(" · playing", " · redare") : ""));
    }

    private void toggleProfilePreview(JSONObject user) {
        JSONObject music = user == null ? null : user.optJSONObject("music");
        if (music == null || music.length() == 0) return;
        if (previewPlayer != null) {
            try {
                if (previewPlayer.isPlaying()) {
                    previewPlayer.pause();
                    updateMusicText();
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        startProfilePreview(user);
    }

    private void releasePlayer() {
        if (previewPlayer != null) {
            try { previewPlayer.stop(); } catch (Exception ignored) {}
            try { previewPlayer.release(); } catch (Exception ignored) {}
            previewPlayer = null;
        }
    }

    private void stopPreview() {
        previewKey = "";
        previewUrl = "";
        releasePlayer();
    }

    private void showMusicDialog(final JSONObject user) {
        if (AppData.currentUser == null) {
            goAuth();
            return;
        }
        final JSONObject current = user == null ? null : user.optJSONObject("music");
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint(tr("Song name, Spotify or Deezer link", "Nume piesă, link Spotify sau Deezer"));
        if (current != null) input.setText(Ui.s(current, "title"));
        FrameLayout wrapper = new FrameLayout(this);
        int pad = Ui.dp(this, 16);
        wrapper.setPadding(pad, pad / 2, pad, 0);
        wrapper.addView(input, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(tr("Profile song", "Melodia profilului"))
            .setView(wrapper)
            .setPositiveButton(tr("Search", "Caută"), null)
            .setNegativeButton(android.R.string.cancel, null);
        if (current != null && current.length() > 0) {
            b.setNeutralButton(tr("Remove song", "Șterge melodia"), new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface dialog, int which) {
                    saveProfileMusic(null);
                }
            });
        }
        final AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String q = input.getText().toString().trim();
                if (q.length() == 0) {
                    toast(tr("Write a song name or link first.", "Scrie mai întâi numele sau linkul."));
                    return;
                }
                dialog.dismiss();
                searchMusic(q);
            }
        });
    }

    private void searchMusic(final String query) {
        toast(tr("Searching Deezer…", "Se caută pe Deezer…"));
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    return new Object[]{Api.musicSearch(MainActivity.this, query), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }

            protected void onPostExecute(Object[] result) {
                if (isFinishing()) return;
                if (result[0] == null) {
                    toast(tr("Could not search for songs. Try again.", "Nu am putut căuta piesele. Încearcă din nou."));
                    return;
                }
                JSONObject res = (JSONObject) result[0];
                JSONArray tracks = Ui.arr(res, "tracks");
                if (tracks.length() == 0) {
                    JSONObject single = res.optJSONObject("track");
                    if (single != null) {
                        tracks = new JSONArray();
                        tracks.put(single);
                    }
                }
                if (tracks.length() == 0) {
                    toast(tr("No song with a free 30-second preview was found.", "Nu am găsit piese cu previzualizare gratuită de 30 de secunde."));
                    return;
                }
                showMusicResults(tracks);
            }
        }.execute();
    }

    private void showMusicResults(final JSONArray tracks) {
        final String[] labels = new String[tracks.length()];
        final JSONObject[] items = new JSONObject[tracks.length()];
        for (int i = 0; i < tracks.length(); i++) {
            JSONObject t = tracks.optJSONObject(i);
            items[i] = t;
            String source = t != null && "spotify".equals(Ui.s(t, "source")) ? "Spotify" : "Deezer";
            String artist = t == null ? "" : Ui.s(t, "artist");
            labels[i] = (t == null ? "" : Ui.s(t, "title") + (artist.length() > 0 ? " — " + artist : "")) + "  (" + source + " · 30s)";
        }
        new AlertDialog.Builder(this)
            .setTitle(tr("Choose a song", "Alege melodia"))
            .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface dialog, int which) {
                    saveProfileMusic(items[which]);
                }
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    private void saveProfileMusic(final JSONObject track) {
        final String token = Prefs.token(this);
        if (token.length() == 0) {
            goAuth();
            return;
        }
        toast(track == null ? tr("Removing the song…", "Se șterge melodia…") : tr("Saving the song…", "Se salvează melodia…"));
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    return new Object[]{Api.setProfileMusic(MainActivity.this, token, track), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }

            protected void onPostExecute(Object[] result) {
                if (isFinishing()) return;
                if (result[0] == null) {
                    String msg = result[1] instanceof Api.ApiException ? ((Api.ApiException) result[1]).getMessage() : "";
                    if (msg == null || msg.length() == 0) msg = tr("Could not save the song. Try again.", "Melodia nu a putut fi salvată. Încearcă din nou.");
                    toast(msg);
                    return;
                }
                JSONObject res = (JSONObject) result[0];
                JSONObject music = res.optJSONObject("music");
                Object stored = music == null ? JSONObject.NULL : music;
                try {
                    if (AppData.currentUser != null) {
                        AppData.currentUser.put("music", stored);
                        Prefs.saveUser(MainActivity.this, AppData.currentUser);
                    }
                    JSONObject stateUser = AppData.findUser(AppData.currentUserId);
                    if (stateUser != null) stateUser.put("music", stored);
                } catch (Exception ignored) {
                }
                if (AppData.currentUser != null) showProfile(AppData.currentUserId);
                toast(music != null
                    ? tr("Song saved. It plays when someone opens your profile.", "Melodia a fost salvată. Pornește când cineva îți deschide profilul.")
                    : tr("Profile song removed.", "Melodia profilului a fost ștearsă."));
            }
        }.execute();
    }

    private void showSearchDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint(tr("Title, author or tag", "Titlu, autor sau etichetă"));
        input.setText(searchQuery);
        FrameLayout wrapper = new FrameLayout(this);
        int pad = Ui.dp(this, 16);
        wrapper.setPadding(pad, pad / 2, pad, 0);
        wrapper.addView(input, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(tr("Search TRILORA", "Caută pe TRILORA"))
            .setView(wrapper)
            .setPositiveButton(tr("Search", "Caută"), null)
            .setNeutralButton(tr("Clear", "Șterge"), null)
            .setNegativeButton(android.R.string.cancel, null);
        final AlertDialog dialog = b.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                searchQuery = input.getText().toString().trim();
                currentTab = "feed";
                dialog.dismiss();
                render();
            }
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                searchQuery = "";
                dialog.dismiss();
                render();
            }
        });
    }

    private void showMenu() {
        final boolean logged = AppData.currentUser != null;
        final java.util.ArrayList<String> list = new java.util.ArrayList<String>();
        list.add(getString(R.string.menu_home));
        list.add(getString(R.string.menu_refresh));
        list.add(getString(R.string.menu_search));
        list.add(getString(R.string.menu_faq));
        list.add(getString(R.string.menu_downloads));
        list.add(getString(R.string.menu_rules));
        final int iBrowse = list.size();
        list.add(tr("Genres & categories", "Genuri și categorii"));
        final int iRadio = list.size();
        list.add(tr("Radio", "Radio"));
        final int iPlaylists = list.size();
        list.add(tr("Playlists", "Playlisturi"));
        final int iAdmin = list.size();
        if (AppData.isAdmin()) list.add(tr("Admin library", "Bibliotecă admin"));
        final int iAccount = list.size();
        list.add(getString(logged ? R.string.menu_my_account : R.string.menu_account));
        final int iMessages = list.size();
        list.add("Messages");
        final int iLang = list.size();
        list.add(getString(R.string.menu_language));
        final int iOut = list.size();
        list.add(getString(R.string.menu_signout));
        final String[] items = list.toArray(new String[list.size()]);
        new AlertDialog.Builder(this)
            .setTitle(R.string.app_name)
            .setItems(items, new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface dialog, int which) {
                    if (which == 0) {
                        currentTab = "feed";
                        currentFilter = "all";
                        searchQuery = "";
                        profileUserId = null;
                        render();
                        loadData(false);
                    } else if (which == 1) {
                        loadData(true);
                    } else if (which == 2) {
                        showSearchDialog();
                    } else if (which == 3) {
                        openInfo("faq");
                    } else if (which == 4) {
                        openInfo("downloads");
                    } else if (which == 5) {
                        openInfo("rules");
                    } else if (which == iBrowse) {
                        openBrowsePicker();
                    } else if (which == iRadio) {
                        startActivity(new Intent(MainActivity.this, RadioActivity.class));
                    } else if (which == iPlaylists) {
                        startActivity(new Intent(MainActivity.this, PlaylistsActivity.class));
                    } else if (which == iAdmin) {
                        startActivity(new Intent(MainActivity.this, AdminLibraryActivity.class));
                    } else if (which == iAccount) {
                        if (AppData.currentUser == null) goAuth();
                        else openInfo("account");
                    } else if (which == iMessages) {
                        startActivity(new Intent(MainActivity.this, MessagesActivity.class));
                    } else if (which == iLang) {
                        toggleLanguage();
                    } else if (which == iOut) {
                        if (AppData.currentUser == null) toast(R.string.menu_not_signed_in);
                        else doLogout();
                    }
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void openBrowsePicker() {
        final String[] kinds = {"music", "video", "image"};
        String[] labels = {tr("Music genres", "Genuri muzicale"), tr("Video categories", "Categorii video"), tr("Image categories", "Categorii imagini")};
        new AlertDialog.Builder(this)
            .setTitle(tr("Browse library", "Răsfoiește biblioteca"))
            .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface dialog, int which) {
                    Intent i = new Intent(MainActivity.this, LibraryActivity.class);
                    i.putExtra("kind", kinds[which]);
                    startActivity(i);
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void doLogout() {
        final String token = Prefs.token(this);
        AppData.clearSession(this);
        ImageLoader.clear();
        offline = false;
        currentTab = "feed";
        searchQuery = "";
        currentFilter = "all";
        profileUserId = null;
        render();
        toast(tr("You are signed out.", "Ai ieșit din cont."));
        new AsyncTask<Void, Void, Void>() {
            protected Void doInBackground(Void... params) {
                try {
                    if (token.length() > 0) Api.postWithToken(MainActivity.this, token, "/auth/logout", new JSONObject());
                } catch (Exception ignored) {
                }
                return null;
            }

            protected void onPostExecute(Void ignored) {
                loadData(false);
            }
        }.execute();
    }

    @Override
    public void onBackPressed() {
        if ("profile".equals(currentTab) && profileUserId != null && !profileUserId.equals(AppData.currentUserId)) {
            profileUserId = null;
            currentTab = "friends";
            render();
            return;
        }
        if (!"feed".equals(currentTab)) {
            currentTab = "feed";
            render();
            return;
        }
        super.onBackPressed();
    }
}
