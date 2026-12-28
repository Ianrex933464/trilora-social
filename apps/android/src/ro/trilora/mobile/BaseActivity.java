package ro.trilora.mobile;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.view.View;
import android.widget.Toast;
import java.util.Locale;

/** Base activity: applies the saved language and holds common navigation. */
public abstract class BaseActivity extends Activity {

    @Override
    public Resources getResources() {
        Resources res = super.getResources();
        Locale locale = new Locale(Prefs.lang(this));
        Configuration cfg = new Configuration(res.getConfiguration());
        if (Build.VERSION.SDK_INT >= 17) {
            cfg.setLocale(locale);
            return createConfigurationContext(cfg).getResources();
        }
        cfg.locale = locale;
        res.updateConfiguration(cfg, res.getDisplayMetrics());
        return res;
    }

    protected boolean isRo() {
        return "ro".equals(Prefs.lang(this));
    }

    protected String tr(String en, String ro) {
        return isRo() ? ro : en;
    }

    protected void toast(String message) {
        Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
    }

    protected void toast(int resId) {
        toast(getString(resId));
    }

    protected void goMain() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    protected void goAuth() {
        startActivity(new Intent(this, AuthActivity.class));
    }

    protected void goUpload() {
        if (Prefs.token(this).length() == 0) {
            toast(R.string.menu_not_signed_in);
            goAuth();
            return;
        }
        startActivity(new Intent(this, UploadActivity.class));
    }

    protected void openInfo(String page) {
        Intent i = new Intent(this, InfoActivity.class);
        i.putExtra("page", page);
        startActivity(i);
    }

    protected void toggleLanguage() {
        Prefs.setLang(this, isRo() ? "en" : "ro");
        recreate();
    }
}
