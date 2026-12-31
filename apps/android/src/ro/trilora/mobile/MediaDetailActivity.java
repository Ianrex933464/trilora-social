package ro.trilora.mobile;

import android.app.AlertDialog;

import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.MediaController;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import java.net.URLEncoder;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Dark media detail page: player stage with timeline, title, likes, views, uploader with follow,
 * tags, comments and a similar clips list. Uses the TRILORA API for every action.
 */
public class MediaDetailActivity extends BaseActivity {
    private ScrollView scroll;
    private ImageView mediaImage;
    private TextView bigPlay;
    private View timelineRow;
    private TextView tvCurrent;
    private TextView tvTotal;
    private TextView tvTitle;
    private TextView btnLike;
    private TextView btnFavorite;
    private TextView btnAddPlaylist;
    private TextView tvViews;
    private TextView tvDurationMeta;
    private TextView tvUploaderAvatar;
    private TextView tvUploaderName;
    private TextView tvUploaderMeta;
    private TextView btnFollow;
    private TextView tvDesc;
    private TextView tvTags;
    private TextView tvDetailType;
    private TextView tvCommentGate;
    private EditText etComment;
    private Button btnPost;
    private View commentForm;
    private LinearLayout commentsContainer;
    private LinearLayout similarContainer;
    private SeekBar seekTimeline;
    private VideoView videoView;
    private MediaController videoController;
    private boolean videoPrepared = false;
    private boolean videoPendingPlay = false;
    private String videoUrl = "";

    private String mediaId;
    private JSONObject media;
    private int positionSec = 0;
    private boolean playing = false;
    private boolean actionRunning = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer audioPlayer;
    private boolean audioPrepared = false;
    private boolean audioPendingPlay = false;
    private String audioUrl = "";
    private int pendingSeekSec = -1;
    private static final String DEMO_AUDIO_URL = "https://raw.githubusercontent.com/Ianrex933464/trilora-social/main/public/audio/demo-track.mp3";

    private final Runnable ticker = new Runnable() {
        public void run() {
            if (!playing || media == null) return;
            if (videoView != null && videoPrepared) {
                try {
                    positionSec = videoView.getCurrentPosition() / 1000;
                } catch (Exception ignored) {
                }
                int d = durationSec();
                if (positionSec > d) positionSec = d;
            } else if (audioPlayer != null && audioPrepared) {
                try {
                    positionSec = audioPlayer.getCurrentPosition() / 1000;
                } catch (Exception ignored) {
                }
                int d = durationSec();
                if (positionSec > d) positionSec = d;
            }
            updateTimeline();
            if (playing) handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_media);

        scroll = (ScrollView) findViewById(R.id.media_scroll);
        mediaImage = (ImageView) findViewById(R.id.media_image);
        bigPlay = (TextView) findViewById(R.id.big_play);
        timelineRow = findViewById(R.id.timeline_row);
        tvCurrent = (TextView) findViewById(R.id.tv_current);
        tvTotal = (TextView) findViewById(R.id.tv_total);
        tvTitle = (TextView) findViewById(R.id.tv_title);
        btnLike = (TextView) findViewById(R.id.btn_like);
        btnFavorite = (TextView) findViewById(R.id.btn_favorite);
        btnAddPlaylist = (TextView) findViewById(R.id.btn_add_playlist);
        tvViews = (TextView) findViewById(R.id.tv_views);
        tvDurationMeta = (TextView) findViewById(R.id.tv_duration_meta);
        tvUploaderAvatar = (TextView) findViewById(R.id.tv_uploader_avatar);
        tvUploaderName = (TextView) findViewById(R.id.tv_uploader_name);
        tvUploaderMeta = (TextView) findViewById(R.id.tv_uploader_meta);
        btnFollow = (TextView) findViewById(R.id.btn_follow);
        tvDesc = (TextView) findViewById(R.id.tv_desc);
        tvTags = (TextView) findViewById(R.id.tv_tags);
        tvDetailType = (TextView) findViewById(R.id.tv_detail_type);
        tvCommentGate = (TextView) findViewById(R.id.tv_comment_gate);
        etComment = (EditText) findViewById(R.id.et_comment);
        btnPost = (Button) findViewById(R.id.btn_post);
        commentForm = findViewById(R.id.comment_form);
        commentsContainer = (LinearLayout) findViewById(R.id.comments_container);
        similarContainer = (LinearLayout) findViewById(R.id.similar_container);
        seekTimeline = (SeekBar) findViewById(R.id.seek_timeline);
        videoView = (VideoView) findViewById(R.id.media_video);
        videoController = new MediaController(this);

        mediaId = getIntent().getStringExtra("mediaId");
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bigPlay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                togglePlay();
            }
        });
        if (videoView != null) {
            videoView.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    togglePlay();
                }
            });
        }
        mediaImage.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (media != null && "image".equals(Ui.s(media, "type"))) {
                    openFullImage(media);
                } else {
                    togglePlay();
                }
            }
        });
        seekTimeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && media != null) {
                    int d = durationSec();
                    if (d > 0) {
                        positionSec = (int) (((long) progress * d) / 100);
                        updateTimeline();
                    }
                }
            }

            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            public void onStopTrackingTouch(SeekBar seekBar) {
                if (media == null) return;
                int ms = positionSec * 1000;
                if (videoView != null && videoPrepared) {
                    try {
                        videoView.seekTo(ms);
                    } catch (Exception ignored) {
                    }
                } else if (audioPlayer != null && audioPrepared) {
                    try {
                        audioPlayer.seekTo(ms);
                    } catch (Exception ignored) {
                    }
                } else if (audioPlayer != null) {
                    pendingSeekSec = positionSec;
                }
                updateTimeline();
            }
        });
        btnLike.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleLike();
            }
        });
        btnFavorite.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleFavoriteMedia();
            }
        });
        btnAddPlaylist.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showAddToPlaylist();
            }
        });
        btnFollow.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleFollow();
            }
        });
        btnPost.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                postComment();
            }
        });
        tvCommentGate.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                goAuth();
            }
        });

        media = AppData.findMedia(mediaId);
        if (media != null) {
            bind();
            refreshInBackground();
        } else {
            refreshInBackground();
        }
    }

    private void refreshInBackground() {
        new AsyncTask<Void, Void, JSONObject>() {
            protected JSONObject doInBackground(Void... params) {
                try {
                    return Api.get(MediaDetailActivity.this, "/bootstrap");
                } catch (Exception e) {
                    return null;
                }
            }

            protected void onPostExecute(JSONObject res) {
                if (isFinishing()) return;
                if (res != null) {
                    AppData.apply(res, MediaDetailActivity.this);
                    JSONObject found = AppData.findMedia(mediaId);
                    if (found != null) {
                        media = found;
                        bind();
                        return;
                    }
                }
                if (media == null) {
                    toast(R.string.detail_not_found);
                    finish();
                }
            }
        }.execute();
    }

    // Opens the full-screen viewer with the whole image (tap the picture again).
    private void openFullImage(JSONObject m) {
        String url = Ui.s(m, "fileUrl");
        if (url.length() == 0) url = Ui.s(m, "url");
        if (url.length() == 0) url = Ui.s(m, "thumb");
        if (url.length() == 0) url = "/images/mp3-thumbnail.jpg";
        Intent i = new Intent(this, ImageViewerActivity.class);
        i.putExtra("url", Api.resolve(this, url));
        i.putExtra("title", Ui.L(m.optJSONObject("title"), this));
        startActivity(i);
    }

    private int durationSec() {
        if (videoView != null && videoPrepared) {
            try {
                int ms = videoView.getDuration();
                if (ms > 0) return ms / 1000;
            } catch (Exception ignored) {
            }
        }
        if (audioPlayer != null && audioPrepared) {
            try {
                int ms = audioPlayer.getDuration();
                if (ms > 0) return ms / 1000;
            } catch (Exception ignored) {
            }
        }
        return media == null ? 0 : media.optInt("duration", 0);
    }

    private void updateTimeline() {
        if (media == null) return;
        int d = durationSec();
        if (d < 0) d = 0;
        tvCurrent.setText(Ui.clock(positionSec));
        tvTotal.setText(Ui.clock(d));
        int progress = d > 0 ? (int) (((long) positionSec * 100) / d) : 0;
        if (progress < 0) progress = 0;
        if (progress > 100) progress = 100;
        seekTimeline.setProgress(progress);
        bigPlay.setText(playing ? "II" : "▶");
        if (videoView != null) {
            boolean showVideo = videoPrepared && videoUrl.length() > 0;
            videoView.setVisibility(showVideo ? View.VISIBLE : View.GONE);
            mediaImage.setVisibility(showVideo ? View.INVISIBLE : View.VISIBLE);
        }
    }

    private void pausePlayback() {
        playing = false;
        audioPendingPlay = false;
        videoPendingPlay = false;
        handler.removeCallbacks(ticker);
        if (videoView != null && videoPrepared) {
            try {
                if (videoView.isPlaying()) videoView.pause();
            } catch (Exception ignored) {
            }
        }
        if (audioPlayer != null && audioPrepared) {
            try {
                if (audioPlayer.isPlaying()) audioPlayer.pause();
            } catch (Exception ignored) {
            }
        }
        updateTimeline();
    }

    private void releaseAudio() {
        handler.removeCallbacks(ticker);
        playing = false;
        audioPrepared = false;
        audioPendingPlay = false;
        pendingSeekSec = -1;
        if (audioPlayer != null) {
            try {
                if (audioPlayer.isPlaying()) audioPlayer.pause();
            } catch (Exception ignored) {
            }
            try {
                audioPlayer.reset();
            } catch (Exception ignored) {
            }
            try {
                audioPlayer.release();
            } catch (Exception ignored) {
            }
            audioPlayer = null;
        }
        audioUrl = "";
        releaseVideo();
    }

    private void releaseVideo() {
        handler.removeCallbacks(ticker);
        if (videoView != null) {
            try {
                videoView.stopPlayback();
            } catch (Exception ignored) {
            }
            try {
                videoView.setVisibility(View.GONE);
            } catch (Exception ignored) {
            }
        }
        if (videoPrepared) {
            playing = false;
            positionSec = 0;
        }
        videoPendingPlay = false;
        videoPrepared = false;
        videoUrl = "";
        if (mediaImage != null) mediaImage.setVisibility(View.VISIBLE);
    }

    private void togglePlay() {
        if (media == null) return;
        String type = Ui.s(media, "type");
        if ("image".equals(type)) return;
        String raw = Ui.s(media, "fileUrl");
        if ("video".equals(type) && videoView != null) {
            if (raw.length() == 0) {
                toast(tr("No video file for this post.", "Această postare nu are fișier video."));
                return;
            }
            toggleVideoPlayback(Api.resolve(this, raw));
            return;
        }
        if (raw.length() == 0) raw = Ui.s(media, "url");
        if (raw.length() == 0 && "music".equals(type)) raw = DEMO_AUDIO_URL;
        if (raw.length() == 0) {
            toast(tr("No audio file for this post.", "Această postare nu are fișier audio."));
            return;
        }
        final String url = Api.resolve(this, raw);
        if (audioPlayer != null && url.equals(audioUrl)) {
            if (playing) {
                pausePlayback();
                return;
            }
            if (audioPrepared) {
                try {
                    audioPlayer.start();
                    playing = true;
                    updateTimeline();
                    handler.removeCallbacks(ticker);
                    handler.post(ticker);
                    return;
                } catch (Exception e) {
                    releaseAudio();
                }
            } else {
                audioPendingPlay = true;
                return;
            }
        }
        releaseAudio();
        audioUrl = url;
        positionSec = 0;
        pendingSeekSec = -1;
        audioPendingPlay = true;
        try {
            final MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDataSource(url);
            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer player) {
                    if (player != audioPlayer) {
                        try { player.release(); } catch (Exception ignored) {}
                        return;
                    }
                    audioPrepared = true;
                    if (pendingSeekSec >= 0) {
                        try { player.seekTo(pendingSeekSec * 1000); } catch (Exception ignored) {}
                        pendingSeekSec = -1;
                    }
                    if (audioPendingPlay) {
                        try {
                            player.start();
                            playing = true;
                            handler.removeCallbacks(ticker);
                            handler.post(ticker);
                        } catch (Exception ignored) {
                        }
                        audioPendingPlay = false;
                    }
                    updateTimeline();
                }
            });
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                public void onCompletion(MediaPlayer player) {
                    playing = false;
                    audioPendingPlay = false;
                    positionSec = 0;
                    handler.removeCallbacks(ticker);
                    try { player.seekTo(0); } catch (Exception ignored) {}
                    updateTimeline();
                }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer player, int what, int extra) {
                    if (player == audioPlayer) {
                        releaseAudio();
                        toast(tr("Could not play the audio. Check the connection and try again.", "Nu am putut reda audio. Verifică conexiunea și încearcă din nou."));
                        updateTimeline();
                    }
                    return true;
                }
            });
            audioPlayer = mp;
            mp.prepareAsync();
        } catch (Exception e) {
            releaseAudio();
            toast(tr("Could not play the audio. Check the connection and try again.", "Nu am putut reda audio. Verifică conexiunea și încearcă din nou."));
            updateTimeline();
        }
    }

    private void toggleVideoPlayback(final String url) {
        if (videoUrl.equals(url) && videoPrepared) {
            if (playing) {
                pausePlayback();
                return;
            }
            try {
                videoView.start();
                playing = true;
                updateTimeline();
                handler.removeCallbacks(ticker);
                handler.post(ticker);
                return;
            } catch (Exception e) {
                releaseAudio();
            }
        }
        releaseAudio();
        videoUrl = url;
        positionSec = 0;
        videoPendingPlay = true;
        try {
            videoView.setMediaController(videoController);
            videoView.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                public void onPrepared(android.media.MediaPlayer player) {
                    videoPrepared = true;
                    if (pendingSeekSec >= 0) {
                        try { videoView.seekTo(pendingSeekSec * 1000); } catch (Exception ignored) {}
                        pendingSeekSec = -1;
                    }
                    if (videoPendingPlay) {
                        try {
                            videoView.start();
                            playing = true;
                            handler.removeCallbacks(ticker);
                            handler.post(ticker);
                        } catch (Exception ignored) {
                        }
                        videoPendingPlay = false;
                    }
                    updateTimeline();
                }
            });
            videoView.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                public void onCompletion(android.media.MediaPlayer player) {
                    playing = false;
                    videoPendingPlay = false;
                    positionSec = 0;
                    handler.removeCallbacks(ticker);
                    try { videoView.seekTo(0); } catch (Exception ignored) {}
                    updateTimeline();
                }
            });
            videoView.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                public boolean onError(android.media.MediaPlayer player, int what, int extra) {
                    boolean oldCodec = what == android.media.MediaPlayer.MEDIA_ERROR_UNSUPPORTED || extra == android.media.MediaPlayer.MEDIA_ERROR_UNSUPPORTED;
                    releaseAudio();
                    toast(oldCodec
                        ? tr("This video uses an old codec that this phone cannot play. Upload it again and TRILORA will convert it.", "Acest video folosește un codec vechi pe care telefonul nu îl poate reda. Încarcă-l din nou și TRILORA îl va converti.")
                        : tr("Could not play the video. Check the connection and try again.", "Nu am putut reda videoclipul. Verifică conexiunea și încearcă din nou."));
                    updateTimeline();
                    return true;
                }
            });
            videoView.setVideoURI(android.net.Uri.parse(url));
            videoView.requestFocus();
            updateTimeline();
        } catch (Exception e) {
            releaseAudio();
            toast(tr("Could not play the video. Check the connection and try again.", "Nu am putut reda videoclipul. Verifică conexiunea și încearcă din nou."));
            updateTimeline();
        }
    }

    private void bind() {
        if (media == null) return;
        final JSONObject m = media;
        String type = Ui.s(m, "type");
        boolean isImage = "image".equals(type);
        if (videoView != null && !"video".equals(type) && videoUrl.length() > 0) {
            pausePlayback();
            releaseVideo();
            media = m;
            updateTimeline();
        }
        int duration = m.optInt("duration", 0);
        String thumb = Ui.s(m, "thumb");
        if (isImage) {
            // Image posts: show the whole picture (fit center) and load the full file.
            mediaImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
            String full = Ui.s(m, "fileUrl");
            if (full.length() == 0) full = Ui.s(m, "url");
            if (full.length() > 0) thumb = full;
        } else {
            mediaImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        }
        if (thumb.length() == 0) {
            mediaImage.setImageResource(R.drawable.mp3_thumb);
        } else {
            ImageLoader.load(mediaImage, Api.resolve(this, thumb));
        }
        tvDetailType.setText(Ui.typeLabelUpper(this, type));
        tvTitle.setText(Ui.L(m.optJSONObject("title"), this));
        tvDesc.setText(Ui.L(m.optJSONObject("description"), this));

        StringBuffer tags = new StringBuffer();
        JSONArray tagArr = Ui.arr(m, "tags");
        for (int i = 0; i < tagArr.length(); i++) {
            String tag = tagArr.optString(i, "");
            if (tag.length() > 0) {
                if (tags.length() > 0) tags.append("   ");
                tags.append("#").append(tag);
            }
        }
        tvTags.setText(tags.toString());

        if (isImage) {
            bigPlay.setVisibility(View.GONE);
            timelineRow.setVisibility(View.GONE);
            tvDurationMeta.setVisibility(View.GONE);
            if (videoView != null) videoView.setVisibility(View.GONE);
            mediaImage.setVisibility(View.VISIBLE);
        } else {
            bigPlay.setVisibility(View.VISIBLE);
            timelineRow.setVisibility(View.VISIBLE);
            tvDurationMeta.setVisibility(View.VISIBLE);
            tvDurationMeta.setText(Ui.clock(durationSec()));
            updateTimeline();
        }

        int views = m.optInt("views", 0);
        tvViews.setText(Ui.number(views, this) + " " + getString(R.string.detail_views));

        int likeCount = Ui.arr(m, "likes").length();
        boolean liked = AppData.isLiked(m, AppData.currentUserId);
        btnLike.setText("♥ " + getString(liked ? R.string.detail_liked : R.string.detail_like) + "  " + likeCount);
        btnLike.setTextColor(liked ? Color.parseColor("#ff5aa8") : Color.parseColor("#ff9dcc"));

        String mid = Ui.s(m, "id");
        boolean fav = AppData.isFavorite("media", mid);
        btnFavorite.setText((fav ? "★ " : "☆ ") + getString(fav ? R.string.detail_liked : R.string.detail_like));
        btnFavorite.setTextColor(fav ? Color.parseColor("#ffd166") : Color.parseColor("#bdbdbd"));
        btnAddPlaylist.setText("+ " + tr("Add to playlist", "Adaugă în playlist"));

        JSONObject owner = AppData.findUser(Ui.s(m, "userId"));
        String ownerName = owner == null ? "TRILORA" : Ui.s(owner, "name");
        Ui.avatar(tvUploaderAvatar, ownerName, owner == null ? "#54758a" : Ui.s(owner, "color"));
        tvUploaderName.setText(ownerName);
        if (owner != null) {
            String meta = Ui.s(owner, "location");
            if (owner.optBoolean("vip", false)) meta = (meta.length() > 0 ? meta + " · " : "") + "VIP";
            tvUploaderMeta.setText(meta.length() > 0 ? meta : "@" + Ui.s(owner, "username"));
            boolean own = AppData.currentUser != null && AppData.currentUserId.equals(Ui.s(owner, "id"));
            btnFollow.setVisibility(own ? View.GONE : View.VISIBLE);
            boolean following = AppData.currentUser != null && AppData.isFollowing(AppData.currentUser, Ui.s(owner, "id"));
            btnFollow.setText(getString(following ? R.string.profile_following : R.string.profile_follow));
        } else {
            tvUploaderMeta.setText("");
            btnFollow.setVisibility(View.GONE);
        }

        boolean logged = AppData.currentUser != null;
        commentForm.setVisibility(logged ? View.VISIBLE : View.GONE);
        tvCommentGate.setVisibility(logged ? View.GONE : View.VISIBLE);

        renderComments();
        renderSimilar();
    }

    private void toggleFavoriteMedia() {
        if (media == null || actionRunning) return;
        if (AppData.currentUser == null) {
            toast(R.string.detail_login_required);
            goAuth();
            return;
        }
        actionRunning = true;
        final String id = mediaId;
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    return new Object[]{Api.toggleFavorite(MediaDetailActivity.this, "media", id), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }

            protected void onPostExecute(Object[] result) {
                actionRunning = false;
                if (isFinishing()) return;
                if (result[0] != null) {
                    AppData.apply((JSONObject) result[0], MediaDetailActivity.this);
                    JSONObject found = AppData.findMedia(id);
                    if (found != null) {
                        media = found;
                        bind();
                    }
                } else if (result[1] != null) {
                    toast(String.valueOf(((Exception) result[1]).getMessage()));
                }
            }
        }.execute();
    }

    private void showAddToPlaylist() {
        if (media == null) return;
        if (AppData.currentUser == null) {
            toast(R.string.detail_login_required);
            goAuth();
            return;
        }
        final String type = Ui.s(media, "type");
        final java.util.List<JSONObject> mine = AppData.playlistsByUser(AppData.currentUserId);
        final java.util.List<JSONObject> matching = new java.util.ArrayList<JSONObject>();
        for (int i = 0; i < mine.size(); i++) {
            JSONObject p = mine.get(i);
            if (type.equals(Ui.s(p, "kind"))) matching.add(p);
        }
        final String[] labels = new String[matching.size() + 1];
        for (int i = 0; i < matching.size(); i++) {
            JSONObject p = matching.get(i);
            labels[i] = Ui.s(p, "title") + "  (" + Ui.arr(p, "items").length() + ")";
        }
        labels[matching.size()] = "+ " + tr("New playlist…", "Playlist nou…");
        new AlertDialog.Builder(this)
            .setTitle(tr("Add to playlist", "Adaugă în playlist"))
            .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                public void onClick(android.content.DialogInterface d, int which) {
                    if (which == matching.size()) {
                        openNewPlaylistAndAdd();
                        return;
                    }
                    final String pid = Ui.s(matching.get(which), "id");
                    final String mid = Ui.s(media, "id");
                    new AsyncTask<Void, Void, Object[]>() {
                        protected Object[] doInBackground(Void... params) {
                            try {
                                return new Object[]{Api.playlistAddItem(MediaDetailActivity.this, pid, mid), null};
                            } catch (Exception e) {
                                return new Object[]{null, e};
                            }
                        }

                        protected void onPostExecute(Object[] result) {
                            if (isFinishing()) return;
                            if (result[0] != null) {
                                AppData.apply((JSONObject) result[0], MediaDetailActivity.this);
                                toast(tr("Added to playlist.", "Adăugat în playlist."));
                            } else if (result[1] != null) {
                                toast(String.valueOf(((Exception) result[1]).getMessage()));
                            }
                        }
                    }.execute();
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }

    private void openNewPlaylistAndAdd() {
        final String type = Ui.s(media, "type");
        final java.util.List<String> before = new java.util.ArrayList<String>();
        for (int i = 0; i < AppData.playlists().length(); i++) {
            JSONObject p = AppData.playlists().optJSONObject(i);
            if (p != null) before.add(Ui.s(p, "id"));
        }
        PlaylistDialogs.showForm(this, null, type, new PlaylistDialogs.OnSubmit() {
            public void submit(String kind, String title, String desc, String visibility, String cover) {
                if (title.length() == 0) {
                    toast(tr("Write a playlist name first.", "Scrie mai întâi un nume pentru playlist."));
                    return;
                }
                final String[] created = {""};
                final String mid = Ui.s(media, "id");
                new AsyncTask<Void, Void, Object[]>() {
                    protected Object[] doInBackground(Void... params) {
                        try {
                            JSONObject payload = Api.createPlaylist(MediaDetailActivity.this, type, title, desc, visibility, cover);
                            // Identify the freshly created playlist from the returned state.
                            String newId = "";
                            JSONObject state = payload == null ? null : payload.optJSONObject("state");
                            JSONArray list = state == null ? new JSONArray() : Ui.arr(state, "playlists");
                            JSONArray check = list.length() > 0 ? list : AppData.playlists();
                            for (int i = 0; i < check.length(); i++) {
                                JSONObject p = check.optJSONObject(i);
                                if (p == null) continue;
                                String id = Ui.s(p, "id");
                                if (!before.contains(id) && AppData.currentUserId.equals(Ui.s(p, "userId"))) {
                                    newId = id;
                                    break;
                                }
                            }
                            if (newId.length() == 0) return new Object[]{payload, new Exception("Playlist was created, but could not be added automatically. Open Playlists to add the item.")};
                            JSONObject after = Api.playlistAddItem(MediaDetailActivity.this, newId, mid);
                            return new Object[]{after, null};
                        } catch (Exception e) {
                            return new Object[]{null, e};
                        }
                    }

                    protected void onPostExecute(Object[] result) {
                        if (isFinishing()) return;
                        if (result[0] != null) {
                            AppData.apply((JSONObject) result[0], MediaDetailActivity.this);
                            toast(tr("Added to new playlist.", "Adăugat în playlistul nou."));
                        } else if (result[1] != null) {
                            toast(String.valueOf(((Exception) result[1]).getMessage()));
                        }
                    }
                }.execute();
            }
        });
    }

    private void renderComments() {
        commentsContainer.removeAllViews();
        List<JSONObject> list = AppData.commentsFor(mediaId);
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.detail_no_comments);
            empty.setTextColor(Color.parseColor("#9a9a9a"));
            empty.setTextSize(12);
            empty.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            commentsContainer.addView(empty);
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            JSONObject cm = list.get(i);
            JSONObject author = AppData.findUser(Ui.s(cm, "userId"));
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            TextView who = new TextView(this);
            who.setText(author == null ? "TRILORA" : Ui.s(author, "name"));
            who.setTextColor(Color.parseColor("#ff7fbd"));
            who.setTextSize(11);
            who.setTypeface(who.getTypeface(), android.graphics.Typeface.BOLD);
            TextView what = new TextView(this);
            Object textObj = cm.opt("text");
            what.setText(textObj instanceof JSONObject ? Ui.L((JSONObject) textObj, this) : String.valueOf(textObj == null ? "" : textObj));
            what.setTextColor(Color.parseColor("#dddddd"));
            what.setTextSize(12);
            what.setLineSpacing(2f, 1f);
            box.addView(who);
            box.addView(what);
            commentsContainer.addView(box);
        }
    }

    private void renderSimilar() {
        similarContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        List<JSONObject> list = AppData.similarMedia(media, 6);
        boolean ro = "ro".equals(Prefs.lang(this));
        for (int i = 0; i < list.size(); i++) {
            final JSONObject m = list.get(i);
            View row = inflater.inflate(R.layout.item_similar, similarContainer, false);
            ImageView thumb = (ImageView) row.findViewById(R.id.similar_thumb);
            TextView dur = (TextView) row.findViewById(R.id.similar_duration);
            TextView title = (TextView) row.findViewById(R.id.similar_title);
            TextView meta = (TextView) row.findViewById(R.id.similar_meta);
            String t = Ui.s(m, "thumb");
            if (t.length() == 0) {
                thumb.setImageResource(R.drawable.mp3_thumb);
            } else {
                ImageLoader.load(thumb, Api.resolve(this, t));
            }
            title.setText(Ui.L(m.optJSONObject("title"), this));
            int d = m.optInt("duration", 0);
            if (d > 0) {
                dur.setText(Ui.clock(d));
                dur.setVisibility(View.VISIBLE);
            } else {
                dur.setVisibility(View.GONE);
            }
            JSONObject owner = AppData.findUser(Ui.s(m, "userId"));
            int views = m.optInt("views", 0);
            String viewsPart = Ui.number(views, this) + (ro ? " vizualizări" : " views");
            meta.setText((owner == null ? "TRILORA" : Ui.s(owner, "name")) + " · " + viewsPart);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    switchMedia(Ui.s(m, "id"));
                }
            });
            similarContainer.addView(row);
        }
    }

    private void switchMedia(String id) {
        JSONObject found = AppData.findMedia(id);
        if (found == null) return;
        releaseAudio();
        positionSec = 0;
        mediaId = id;
        media = found;
        bind();
        scroll.scrollTo(0, 0);
    }

    private void toggleLike() {
        if (media == null || actionRunning) return;
        if (AppData.currentUser == null) {
            toast(R.string.detail_login_required);
            goAuth();
            return;
        }
        actionRunning = true;
        final String id = mediaId;
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    return new Object[]{Api.post(MediaDetailActivity.this, "/media/" + id + "/like", new JSONObject()), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }

            protected void onPostExecute(Object[] result) {
                actionRunning = false;
                if (isFinishing()) return;
                if (result[0] != null) {
                    AppData.apply((JSONObject) result[0], MediaDetailActivity.this);
                    JSONObject found = AppData.findMedia(id);
                    if (found != null) {
                        media = found;
                        bind();
                    }
                } else {
                    toast(R.string.detail_like_error);
                }
            }
        }.execute();
    }

    private void toggleFollow() {
        if (media == null || actionRunning) return;
        if (AppData.currentUser == null) {
            toast(R.string.detail_login_required);
            goAuth();
            return;
        }
        JSONObject owner = AppData.findUser(Ui.s(media, "userId"));
        if (owner == null) return;
        final String username = Ui.s(owner, "username");
        if (username.length() == 0) return;
        actionRunning = true;
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    String encoded = URLEncoder.encode(username, "UTF-8");
                    return new Object[]{Api.post(MediaDetailActivity.this, "/users/" + encoded + "/follow", new JSONObject()), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }

            protected void onPostExecute(Object[] result) {
                actionRunning = false;
                if (isFinishing()) return;
                if (result[0] != null) {
                    JSONObject res = (JSONObject) result[0];
                    AppData.apply(res, MediaDetailActivity.this);
                    JSONObject found = AppData.findMedia(mediaId);
                    if (found != null) media = found;
                    bind();
                    JSONObject resultObj = res.optJSONObject("result");
                    if (resultObj != null) {
                        toast(getString(resultObj.optBoolean("following", false) ? R.string.profile_following : R.string.profile_follow));
                    }
                } else {
                    toast(R.string.profile_follow_error);
                }
            }
        }.execute();
    }

    private void postComment() {
        if (media == null || actionRunning) return;
        if (AppData.currentUser == null) {
            toast(R.string.detail_login_required);
            goAuth();
            return;
        }
        final String text = etComment.getText().toString().trim();
        if (text.length() == 0) {
            toast(R.string.detail_comment_empty);
            return;
        }
        actionRunning = true;
        btnPost.setEnabled(false);
        final String id = mediaId;
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    JSONObject body = new JSONObject();
                    body.put("text", text);
                    return new Object[]{Api.post(MediaDetailActivity.this, "/media/" + id + "/comments", body), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }

            protected void onPostExecute(Object[] result) {
                actionRunning = false;
                if (isFinishing()) return;
                btnPost.setEnabled(true);
                if (result[0] != null) {
                    AppData.apply((JSONObject) result[0], MediaDetailActivity.this);
                    JSONObject found = AppData.findMedia(id);
                    if (found != null) {
                        media = found;
                        etComment.setText("");
                        bind();
                        toast(R.string.detail_comment_added);
                    }
                } else {
                    toast(R.string.detail_error);
                }
            }
        }.execute();
    }

    @Override
    protected void onPause() {
        if (playing) {
            pausePlayback();
            if (bigPlay != null) bigPlay.setText("▶");
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        releaseAudio();
        if (videoView != null) {
            try {
                videoView.setOnErrorListener(null);
                videoView.stopPlayback();
            } catch (Exception ignored) {
            }
        }
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
