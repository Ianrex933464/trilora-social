package ro.trilora.mobile;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import org.json.JSONObject;

/** Shared create/edit playlist form used by the playlist screens and media detail. */
public final class PlaylistDialogs {
    private PlaylistDialogs() {
    }

    public interface OnSubmit {
        void submit(String kind, String title, String description, String visibility, String coverUrl);
    }

    public static void showForm(final BaseActivity a, final JSONObject existing, final String forcedKind, final OnSubmit cb) {
        final boolean ro = "ro".equals(Prefs.lang(a));
        final String[] kinds = {"music", "video", "image"};
        final String[] kindLabels = ro ? new String[]{"Muzică", "Video", "Imagine"} : new String[]{"Music", "Video", "Image"};
        final String[] visibilities = {"public", "private"};
        final String[] visLabels = ro ? new String[]{"Public", "Privat (doar eu)"} : new String[]{"Public", "Private (only me)"};

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(a, 16);
        box.setPadding(pad, pad / 2, pad, 0);

        final EditText title = new EditText(a);
        title.setHint(ro ? "Nume playlist" : "Playlist name");
        title.setSingleLine(true);
        if (existing != null) title.setText(Ui.s(existing, "title"));
        box.addView(title);

        final EditText desc = new EditText(a);
        desc.setHint(ro ? "Descriere (opțional)" : "Description (optional)");
        desc.setSingleLine(false);
        if (existing != null) desc.setText(Ui.s(existing, "description"));
        box.addView(desc);

        final EditText cover = new EditText(a);
        cover.setHint(ro ? "URL copertă (opțional)" : "Cover image URL (optional)");
        cover.setSingleLine(true);
        if (existing != null) cover.setText(Ui.s(existing, "coverUrl"));
        box.addView(cover);

        TextView kl = new TextView(a);
        kl.setText(ro ? "Tip conținut" : "Content type");
        kl.setTextColor(Color.parseColor("#555555"));
        kl.setTextSize(11);
        box.addView(kl);
        final Spinner kindSp = new Spinner(a);
        ArrayAdapter<String> ka = new ArrayAdapter<String>(a, android.R.layout.simple_spinner_item, kindLabels);
        ka.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        kindSp.setAdapter(ka);
        String initKind = existing != null ? Ui.s(existing, "kind") : (forcedKind == null ? "music" : forcedKind);
        for (int i = 0; i < kinds.length; i++) if (kinds[i].equals(initKind)) kindSp.setSelection(i);
        boolean lockKind = existing != null || (forcedKind != null && forcedKind.length() > 0);
        kindSp.setEnabled(!lockKind);
        box.addView(kindSp);

        TextView vl = new TextView(a);
        vl.setText(ro ? "Vizibilitate" : "Visibility");
        vl.setTextColor(Color.parseColor("#555555"));
        vl.setTextSize(11);
        box.addView(vl);
        final Spinner visSp = new Spinner(a);
        ArrayAdapter<String> va = new ArrayAdapter<String>(a, android.R.layout.simple_spinner_item, visLabels);
        va.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        visSp.setAdapter(va);
        if (existing != null && "public".equals(Ui.s(existing, "visibility"))) visSp.setSelection(0);
        else if (existing != null) visSp.setSelection(1);
        box.addView(visSp);

        new AlertDialog.Builder(a)
            .setTitle(existing == null ? (ro ? "Playlist nou" : "New playlist") : (ro ? "Editează playlistul" : "Edit playlist"))
            .setView(box)
            .setPositiveButton(ro ? "Salvează" : "Save", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int which) {
                    String k = kinds[kindSp.getSelectedItemPosition() < 0 ? 0 : kindSp.getSelectedItemPosition()];
                    String v = visibilities[visSp.getSelectedItemPosition() < 0 ? 0 : visSp.getSelectedItemPosition()];
                    cb.submit(k, title.getText().toString().trim(), desc.getText().toString().trim(), v, cover.getText().toString().trim());
                }
            })
            .setNegativeButton(R.string.menu_cancel, null)
            .show();
    }
}
