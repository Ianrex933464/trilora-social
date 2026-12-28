package ro.trilora.mobile;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * Full-screen image viewer. The whole picture is shown (fit center, never cropped).
 * Tap the picture or the close button to go back.
 */
public class ImageViewerActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_image_viewer);
        final ImageView image = (ImageView) findViewById(R.id.full_image);
        TextView title = (TextView) findViewById(R.id.full_image_title);
        String url = getIntent().getStringExtra("url");
        String name = getIntent().getStringExtra("title");
        if (name != null && name.length() > 0) title.setText(name);
        ImageLoader.load(image, url);
        View.OnClickListener close = new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        };
        image.setOnClickListener(close);
        title.setOnClickListener(close);
        findViewById(R.id.full_image_close).setOnClickListener(close);
    }
}
