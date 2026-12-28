package ro.trilora.mobile;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/**
 * Classic photo-feed card: header with avatar and badge, large cover, action strip,
 * likes line, caption and comment link. The look is early photo-feed simple, but
 * uses only the original TRILORA palette and 2009-style card borders.
 */
public class FeedAdapter extends BaseAdapter {
    private final Context context;
    private final LayoutInflater inflater;
    private List<JSONObject> items = new ArrayList<JSONObject>();

    public FeedAdapter(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public void setItems(List<JSONObject> list) {
        items = list == null ? new ArrayList<JSONObject>() : list;
        notifyDataSetChanged();
    }

    public int getCount() {
        return items.size();
    }

    public JSONObject getItem(int position) {
        return items.get(position);
    }

    public long getItemId(int position) {
        return position;
    }

    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_feed, parent, false);
            h = new Holder();
            h.avatar = (TextView) convertView.findViewById(R.id.feed_avatar);
            h.author = (TextView) convertView.findViewById(R.id.feed_author);
            h.meta = (TextView) convertView.findViewById(R.id.feed_meta);
            h.type = (TextView) convertView.findViewById(R.id.feed_type);
            h.image = (ImageView) convertView.findViewById(R.id.feed_image);
            h.duration = (TextView) convertView.findViewById(R.id.feed_duration);
            h.likes = (TextView) convertView.findViewById(R.id.feed_likes);
            h.views = (TextView) convertView.findViewById(R.id.feed_views);
            h.caption = (TextView) convertView.findViewById(R.id.feed_caption);
            h.comments = (TextView) convertView.findViewById(R.id.feed_comments);
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }

        JSONObject m = items.get(position);
        boolean ro = "ro".equals(Prefs.lang(context));
        String type = Ui.s(m, "type");
        JSONObject owner = AppData.findUser(Ui.s(m, "userId"));
        String name = owner == null ? "TRILORA" : Ui.s(owner, "name");
        String color = owner == null ? "#54758a" : Ui.s(owner, "color");
        Ui.avatar(h.avatar, name, color);
        h.author.setText(name);

        int duration = m.optInt("duration", 0);
        String meta = Ui.typeLabel(context, type);
        if (duration > 0 && !"image".equals(type)) meta = meta + " · " + Ui.clock(duration);
        String category = Ui.s(m, "category");
        if (category.length() > 0) meta = meta + " · " + category;
        h.meta.setText(meta);
        h.type.setText(Ui.typeLabelUpper(context, type));

        // Cover image. The mp3 thumbnail is the default for music and for posts without a thumb.
        String thumb = Ui.s(m, "thumb");
        if ("image".equals(type)) {
            String full = Ui.s(m, "url");
            if (full.length() > 0) thumb = full;
            h.image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        } else {
            h.image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        }
        if (thumb.length() == 0) {
            h.image.setImageResource(R.drawable.mp3_thumb);
        } else {
            ImageLoader.load(h.image, Api.resolve(context, thumb));
        }

        if (duration > 0 && !"image".equals(type)) {
            h.duration.setVisibility(View.VISIBLE);
            h.duration.setText(Ui.clock(duration));
        } else {
            h.duration.setVisibility(View.GONE);
        }

        int likeCount = Ui.arr(m, "likes").length();
        if (likeCount == 0) {
            h.likes.setText(ro ? "Fii primul care apreciază" : "Be the first to like this");
        } else {
            h.likes.setText(Ui.number(likeCount, context) + (likeCount == 1 ? (ro ? " apreciere" : " like") : (ro ? " aprecieri" : " likes")));
        }

        int views = m.optInt("views", 0);
        String viewLabel;
        if (ro) viewLabel = views == 1 ? "vizualizare" : "vizualizări";
        else viewLabel = views == 1 ? "view" : "views";
        h.views.setText(Ui.number(views, context) + " " + viewLabel);

        String title = Ui.L(m.optJSONObject("title"), context);
        SpannableStringBuilder caption = new SpannableStringBuilder();
        caption.append(name);
        caption.setSpan(new StyleSpan(Typeface.BOLD), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        caption.setSpan(new ForegroundColorSpan(Color.parseColor("#1f2a2e")), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (title.length() > 0) {
            caption.append("  ");
            caption.append(title);
        }
        h.caption.setText(caption);

        int n = AppData.commentsFor(Ui.s(m, "id")).size();
        if (n == 0) {
            h.comments.setText(ro ? "Fii primul care comentează" : "Be the first to comment");
        } else {
            h.comments.setText(ro
                    ? "Vezi toate cele " + Ui.number(n, context) + (n == 1 ? " comentariu" : " comentarii")
                    : "View all " + Ui.number(n, context) + (n == 1 ? " comment" : " comments"));
        }
        return convertView;
    }

    private static class Holder {
        TextView avatar;
        TextView author;
        TextView meta;
        TextView type;
        ImageView image;
        TextView duration;
        TextView likes;
        TextView views;
        TextView caption;
        TextView comments;
    }
}
