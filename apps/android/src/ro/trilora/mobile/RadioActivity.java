package ro.trilora.mobile;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Native radio player: streams authorized station tracks from the TRILORA backend. */
public class RadioActivity extends ExpansionBaseActivity {
    private final Handler handler = new Handler();
    private MediaPlayer player;
    private boolean prepared = false;
    private boolean playing = false;
    private boolean pendingPlay = false;
    private boolean shuffle = false;
    private JSONObject station;
    private List<JSONObject> tracks = new ArrayList<JSONObject>();
    private int index = 0;

    private TextView stationTitle;
    private TextView nowTitle;
    private TextView nowMeta;
    private ImageView artwork;
    private SeekBar seek;
    private SeekBar volume;
    private TextView timeNow;
    private TextView timeTotal;
    private TextView btnPlay;
    private TextView btnFav;
    private TextView btnShuffle;
    private LinearLayout queueBox;

    private final Runnable ticker = new Runnable() {
        public void run() {
            updateProgress();
            if (playing) handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupPage(tr("Radio", "Radio"), true);
        buildUi();
        List<JSONObject> stations = activeStations();
        if (!stations.isEmpty()) selectStation(stations.get(0));
        renderStation();
        refreshBootstrap(new Runnable() {
            public void run() {
                if (station != null) {
                    JSONObject fresh = AppData.findStation(Ui.s(station, "id"));
                    if (fresh != null) selectStation(fresh);
                }
                renderStation();
            }
        });
    }

    private List<JSONObject> activeStations() {
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONArray a = AppData.radioStations();
        for (int i = 0; i < a.length(); i++) {
            JSONObject s = a.optJSONObject(i);
            if (s != null && s.optBoolean("active", true)) out.add(s);
        }
        return out;
    }

    private void buildUi() {
        LinearLayout head = row();
        stationTitle = heading("");
        stationTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(stationTitle);
        TextView choose = action(tr("Choose station ▾", "Alege stația ▾"));
        choose.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showStationPicker();
            }
        });
        head.addView(choose);
        content.addView(head);

        LinearLayout pc = card();
        artwork = new ImageView(this);
        artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.dp(this, 120), Ui.dp(this, 120));
        alp.gravity = Gravity.CENTER_HORIZONTAL;
        alp.bottomMargin = Ui.dp(this, 8);
        pc.addView(artwork, alp);
        nowTitle = new TextView(this);
        nowTitle.setTextColor(Color.WHITE);
        nowTitle.setTextSize(16);
        nowTitle.setGravity(Gravity.CENTER_HORIZONTAL);
        nowTitle.setTypeface(nowTitle.getTypeface(), android.graphics.Typeface.BOLD);
        pc.addView(nowTitle);
        nowMeta = muted("");
        nowMeta.setGravity(Gravity.CENTER_HORIZONTAL);
        pc.addView(nowMeta);

        seek = new SeekBar(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 8);
        pc.addView(seek, slp);
        LinearLayout times = row();
        timeNow = muted("0:00");
        timeTotal = muted("0:00");
        times.addView(timeNow);
        TextView spacer = new TextView(this);
        times.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        times.addView(timeTotal);
        pc.addView(times);

        LinearLayout controls = row();
        controls.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView prev = chip("⏮", false);
        btnPlay = chip("▶ " + tr("Play", "Redă"), true);
        TextView next = chip("⏭", false);
        btnShuffle = chip(tr("Shuffle", "Aleatoriu"), false);
        btnFav = chip(tr("☆ Favorite", "☆ Favorit"), false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = Ui.dp(this, 4);
        clp.rightMargin = Ui.dp(this, 4);
        controls.addView(prev, clp);
        controls.addView(btnPlay, clp);
        controls.addView(next, clp);
        LinearLayout second = row();
        second.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp2.leftMargin = Ui.dp(this, 4);
        clp2.rightMargin = Ui.dp(this, 4);
        clp2.topMargin = Ui.dp(this, 8);
        second.addView(btnShuffle, clp2);
        second.addView(btnFav, clp2);
        LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ccp.topMargin = Ui.dp(this, 12);
        pc.addView(controls, ccp);
        pc.addView(second);

        LinearLayout volRow = row();
        volRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView vl = muted(tr("Volume", "Volum"));
        volRow.addView(vl);
        volume = new SeekBar(this);
        final AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        volume.setMax(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        volume.setProgress(am.getStreamVolume(AudioManager.STREAM_MUSIC));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) am.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
            }

            public void onStartTrackingTouch(SeekBar sb) {
            }

            public void onStopTrackingTouch(SeekBar sb) {
            }
        });
        volRow.addView(volume, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        pc.addView(volRow);
        content.addView(pc);

        prev.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                step(false);
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                step(true);
            }
        });
        btnPlay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                togglePlay();
            }
        });
        btnShuffle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                shuffle = !shuffle;
                renderStation();
            }
        });
        btnFav.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleFavorite();
            }
        });
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && player != null && prepared) {
                    try {
                        player.seekTo(progress);
                    } catch (Exception ignored) {
                    }
                }
            }

            public void onStartTrackingTouch(SeekBar sb) {
            }

            public void onStopTrackingTouch(SeekBar sb) {
            }
        });

        content.addView(heading(tr("Station queue", "Lista stației")));
        queueBox = new LinearLayout(this);
        queueBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(queueBox);
    }

    private void showStationPicker() {
        final List<JSONObject> stations = activeStations();
        if (stations.isEmpty()) {
            toast(tr("No radio stations available.", "Nu există stații radio."));
            return;
        }
        String[] labels = new String[stations.size()];
        for (int i = 0; i < stations.size(); i++) {
            JSONObject s = stations.get(i);
            String name = Ui.L(s.optJSONObject("name"), this);
            int n = Ui.arr(s, "tracks").length();
            labels[i] = (name.length() == 0 ? Ui.s(s, "slug") : name) + "  (" + n + ")";
        }
        new AlertDialog.Builder(this)
            .setTitle(tr("Choose a station", "Alege o stație"))
            .setItems(labels, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    selectStation(stations.get(which));
                    renderStation();
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void selectStation(JSONObject s) {
        boolean changed = station == null || !Ui.s(s, "id").equals(Ui.s(station, "id"));
        station = s;
        if (!changed) {
            // Keep the current index if the track still exists.
            tracks = new ArrayList<JSONObject>();
            JSONArray a = Ui.arr(s, "tracks");
            for (int i = 0; i < a.length(); i++) {
                JSONObject t = a.optJSONObject(i);
                if (t != null) tracks.add(t);
            }
            if (index >= tracks.size()) index = 0;
            return;
        }
        release();
        tracks = new ArrayList<JSONObject>();
        JSONArray a = Ui.arr(s, "tracks");
        for (int i = 0; i < a.length(); i++) {
            JSONObject t = a.optJSONObject(i);
            if (t != null) tracks.add(t);
        }
        index = 0;
    }

    private void renderStation() {
        if (station == null) {
            stationTitle.setText(tr("No station", "Nicio stație"));
            nowTitle.setText(tr("No station available", "Nicio stație disponibilă"));
            nowMeta.setText("");
            artwork.setImageDrawable(null);
            queueBox.removeAllViews();
            return;
        }
        String name = Ui.L(station.optJSONObject("name"), this);
        if (name.length() == 0) name = Ui.s(station, "slug");
        stationTitle.setText(name);
        String art = Ui.s(station, "artworkUrl");
        if (art.length() == 0) art = defaultArtwork();
        if (art.length() == 0) {
            artwork.setImageResource(R.drawable.mp3_thumb);
        } else {
            ImageLoader.load(artwork, Api.resolve(this, art));
        }
        if (tracks.isEmpty()) {
            nowTitle.setText(tr("No tracks yet", "Încă nu există piese"));
            nowMeta.setText(tr("This station has no uploaded TRILORA tracks or licensed tracks yet.", "Stația nu are încă piese TRILORA sau piese licențiate."));
            timeNow.setText("0:00");
            timeTotal.setText("0:00");
            seek.setProgress(0);
        } else {
            JSONObject t = currentTrack();
            nowTitle.setText(Ui.s(t, "title"));
            String meta = Ui.s(t, "artist");
            String album = Ui.s(t, "album");
            if (album.length() > 0 && !album.equals(Ui.s(t, "artist"))) meta += (meta.length() > 0 ? " · " : "") + album;
            meta += (meta.length() > 0 ? " · " : "") + tr("track ", "piesa ") + (index + 1) + "/" + tracks.size();
            String src = "media".equals(Ui.s(t, "source")) ? tr("TRILORA upload", "Încărcare TRILORA") : tr("licensed track", "piesă licențiată");
            nowMeta.setText(meta + " · " + src);
            if (player == null || !prepared) {
                timeNow.setText("0:00");
                int d = t.optInt("duration", 0);
                timeTotal.setText(Ui.clock(d));
                seek.setMax(100);
                seek.setProgress(0);
            }
        }
        String sid = Ui.s(station, "id");
        boolean fav = AppData.isFavorite("station", sid);
        btnFav.setText(fav ? "★ " + tr("Favorite", "Favorit") : "☆ " + tr("Favorite", "Favorit"));
        btnFav.setTextColor(fav ? Color.parseColor("#ffd166") : Color.WHITE);
        btnShuffle.setText(shuffle ? tr("Shuffle ✓", "Aleatoriu ✓") : tr("Shuffle", "Aleatoriu"));
        btnShuffle.setTextColor(shuffle ? Color.parseColor("#ffd166") : Color.WHITE);
        btnPlay.setText(playing ? "II " + tr("Pause", "Pauză") : "▶ " + tr("Play", "Redă"));

        queueBox.removeAllViews();
        for (int i = 0; i < tracks.size(); i++) {
            final int pos = i;
            final JSONObject t = tracks.get(i);
            LinearLayout c = card();
            String indicator = (i == index ? "▶ " : "") + (i + 1) + ". " + Ui.s(t, "title");
            TextView tt = heading(indicator);
            tt.setTextSize(13);
            tt.setPadding(0, 0, 0, Ui.dp(this, 2));
            c.addView(tt);
            String meta = Ui.s(t, "artist");
            if (Ui.s(t, "album").length() > 0 && !Ui.s(t, "album").equals(meta)) meta += (meta.length() > 0 ? " · " : "") + Ui.s(t, "album");
            meta += (meta.length() > 0 ? " · " : "") + Ui.clock(t.optInt("duration", 0));
            c.addView(muted(meta));
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    playIndex(pos, true);
                }
            });
            queueBox.addView(c);
        }
    }

    private String defaultArtwork() {
        if (tracks.isEmpty()) return "";
        for (int i = 0; i < tracks.size(); i++) {
            String a = Ui.s(tracks.get(i), "artworkUrl");
            if (a.length() > 0) return a;
        }
        return "";
    }

    private JSONObject currentTrack() {
        if (tracks.isEmpty()) return null;
        if (index < 0 || index >= tracks.size()) index = 0;
        return tracks.get(index);
    }

    private void togglePlay() {
        if (tracks.isEmpty()) return;
        if (player == null || !prepared) {
            playIndex(index, true);
            return;
        }
        try {
            if (player.isPlaying()) {
                player.pause();
                playing = false;
                handler.removeCallbacks(ticker);
            } else {
                player.start();
                playing = true;
                handler.post(ticker);
            }
        } catch (Exception e) {
            toast(tr("Playback error.", "Eroare de redare."));
        }
        renderStation();
    }

    private void step(boolean forward) {
        if (tracks.isEmpty()) return;
        if (shuffle) {
            playIndex(nextShuffleIndex(), true);
            return;
        }
        int n = forward ? index + 1 : index - 1;
        if (n < 0) n = tracks.size() - 1;
        if (n >= tracks.size()) n = 0;
        playIndex(n, true);
    }

    private int nextShuffleIndex() {
        if (tracks.size() <= 1) return 0;
        int n = index;
        while (n == index) n = (int) (Math.random() * tracks.size());
        return n;
    }

    private void playIndex(int pos, boolean autoStart) {
        if (pos < 0 || pos >= tracks.size()) return;
        index = pos;
        releasePlayerOnly();
        playing = false;
        pendingPlay = autoStart;
        renderStation();
        String raw = Ui.s(tracks.get(pos), "audioUrl");
        if (raw.length() == 0) {
            toast(tr("This track has no audio URL.", "Piesa nu are URL audio."));
            return;
        }
        final String url = Api.resolve(this, raw);
        final String wantStation = Ui.s(station, "id");
        final String wantTrack = Ui.s(tracks.get(pos), "id");
        player = new MediaPlayer();
        player.setAudioStreamType(AudioManager.STREAM_MUSIC);
        player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            public void onPrepared(MediaPlayer mp) {
                if (station == null || !wantStation.equals(Ui.s(station, "id"))) return;
                JSONObject cur = currentTrack();
                if (cur == null || !wantTrack.equals(Ui.s(cur, "id"))) return;
                prepared = true;
                seek.setMax(mp.getDuration());
                timeTotal.setText(Ui.clock(mp.getDuration() / 1000));
                if (pendingPlay) {
                    pendingPlay = false;
                    mp.start();
                    playing = true;
                    handler.removeCallbacks(ticker);
                    handler.post(ticker);
                    renderStation();
                }
            }
        });
        player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
            public void onCompletion(MediaPlayer mp) {
                playing = false;
                handler.removeCallbacks(ticker);
                if (shuffle) playIndex(nextShuffleIndex(), true);
                else {
                    int n = index + 1;
                    if (n >= tracks.size()) n = 0;
                    playIndex(n, true);
                }
            }
        });
        player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            public boolean onError(MediaPlayer mp, int what, int extra) {
                playing = false;
                prepared = false;
                handler.removeCallbacks(ticker);
                toast(tr("Could not play this track.", "Nu s-a putut reda piesa."));
                renderStation();
                return true;
            }
        });
        try {
            nowMeta.setText(tr("Buffering…", "Se încarcă…"));
            player.setDataSource(url);
            player.prepareAsync();
        } catch (Exception e) {
            toast(tr("Could not play this track.", "Nu s-a putut reda piesa."));
            releasePlayerOnly();
            renderStation();
        }
    }

    private void updateProgress() {
        if (player == null || !prepared) return;
        try {
            int pos = player.getCurrentPosition();
            int dur = player.getDuration();
            if (dur > 0) {
                seek.setMax(dur);
                seek.setProgress(pos);
            }
            timeNow.setText(Ui.clock(pos / 1000));
            timeTotal.setText(Ui.clock(dur / 1000));
        } catch (Exception ignored) {
        }
    }

    private void releasePlayerOnly() {
        handler.removeCallbacks(ticker);
        prepared = false;
        pendingPlay = false;
        if (player != null) {
            try {
                if (player.isPlaying()) player.pause();
            } catch (Exception ignored) {
            }
            try {
                player.reset();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
    }

    private void release() {
        playing = false;
        releasePlayerOnly();
    }

    private void toggleFavorite() {
        if (station == null) return;
        if (AppData.currentUser == null) {
            toast(R.string.menu_not_signed_in);
            goAuth();
            return;
        }
        final String sid = Ui.s(station, "id");
        runTask(new Task() {
            public JSONObject run() throws Exception {
                return Api.toggleFavorite(RadioActivity.this, "station", sid);
            }
        }, new Callback() {
            public void done(JSONObject payload, String error) {
                if (error != null) return;
                JSONObject fresh = AppData.findStation(sid);
                if (fresh != null) station = fresh;
                renderStation();
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (playing && player != null) {
            try {
                player.pause();
                playing = false;
                handler.removeCallbacks(ticker);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        release();
        super.onDestroy();
    }
}
