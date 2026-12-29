package ro.trilora.mobile;

import android.content.Context;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * TRILORA client for the existing Supabase project, compatible with Android 4.0+.
 *
 * All requests go to the fixed official TRILORA Supabase project (the server cannot be changed):
 *   - Auth       /auth/v1      (signup, password login, logout)
 *   - PostgREST  /rest/v1      (app_state and TRILORA action RPCs; RLS applies)
 *   - Storage    /storage/v1   (uploaded files in the trilora-media bucket)
 * Only the public publishable key is embedded. Never put a secret key in the app.
 */
public final class Api {
    private static boolean tlsPrepared = false;

    private Api() {
    }

    public static class ApiException extends Exception {
        public final int status;
        public final String code;

        public ApiException(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code == null ? "" : code;
        }
    }

    /** Makes TLS 1.2 available on Android versions that support it but do not enable it by default. */
    private static synchronized void prepareTls() {
        if (tlsPrepared) return;
        tlsPrepared = true;
        try {
            SSLContext sc = SSLContext.getInstance("TLSv1.2");
            sc.init(null, null, null);
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
        } catch (Throwable ignored) {
            // Older Android releases keep their platform default.
        }
    }

    /** Supabase project URL (accepts the project URL or a full REST/Auth URL). */
    public static String base(Context c) {
        return projectBase(c);
    }

    private static String projectBase(Context c) {
        String s = Prefs.serverUrl(c).trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        int i = s.indexOf("/rest/v1");
        if (i > 0) s = s.substring(0, i);
        i = s.indexOf("/auth/v1");
        if (i > 0) s = s.substring(0, i);
        i = s.indexOf("/api/");
        if (i > 0) s = s.substring(0, i);
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public static String origin(Context c) {
        return projectBase(c);
    }

    /** Resolves stored media paths. Relative /images/ assets are served from the public project repository. */
    public static String resolve(Context c, String path) {
        if (path == null || path.length() == 0) return "";
        if (path.startsWith("http://") || path.startsWith("https://")) return path;
        if (path.startsWith("/images/")) {
            return "https://raw.githubusercontent.com/Ianrex933464/trilora-social/main/public" + path;
        }
        if (path.startsWith("/")) return projectBase(c) + path;
        return projectBase(c) + "/" + path;
    }

    public static JSONObject get(Context c, String path) throws ApiException {
        return request(c, "GET", path, null, Prefs.token(c));
    }

    public static JSONObject getPublic(Context c, String path) throws ApiException {
        return request(c, "GET", path, null, "");
    }

    public static JSONObject post(Context c, String path, JSONObject body) throws ApiException {
        return request(c, "POST", path, body, Prefs.token(c));
    }

    public static JSONObject postPublic(Context c, String path, JSONObject body) throws ApiException {
        return request(c, "POST", path, body, "");
    }

    /** POST with an explicit token (used for signing out after the local session is already cleared). */
    public static JSONObject postWithToken(Context c, String token, String path, JSONObject body) throws ApiException {
        return request(c, "POST", path, body, token == null ? "" : token);
    }

    // ------------------------------------------------------------------
    // Low level HTTP
    // ------------------------------------------------------------------

    private static class Raw {
        int status;
        String text;
    }

    private static Raw send(Context c, String method, String fullUrl, String jsonBody, String token, byte[] rawBytes, String rawContentType) throws ApiException {
        prepareTls();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(fullUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(30000);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("apikey", Prefs.publishableKey(c));
            conn.setRequestProperty("User-Agent", "TRILORA-Android/1.0");
            if (token != null && token.length() > 0) {
                conn.setRequestProperty("Authorization", "Bearer " + token);
            }
            byte[] out = null;
            if (rawBytes != null) {
                out = rawBytes;
                conn.setRequestProperty("Content-Type", rawContentType == null ? "application/octet-stream" : rawContentType);
            } else if (jsonBody != null) {
                out = jsonBody.getBytes("UTF-8");
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            }
            if (out != null) {
                conn.setDoOutput(true);
                conn.setFixedLengthStreamingMode(out.length);
                OutputStream os = conn.getOutputStream();
                os.write(out);
                os.flush();
                os.close();
            }
            int status = conn.getResponseCode();
            InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = readAll(is);
            if (is != null) {
                try {
                    is.close();
                } catch (Exception ignored) {
                }
            }
            if (status >= 400) throw errorFrom(status, text);
            Raw raw = new Raw();
            raw.status = status;
            raw.text = text;
            return raw;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            String msg = e.getMessage();
            throw new ApiException(0, "network", msg == null || msg.length() == 0 ? "Network error" : msg);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static ApiException errorFrom(int status, String text) {
        String message = "";
        String code = "";
        try {
            if (text != null && text.trim().length() > 0) {
                Object parsed = new JSONTokener(text).nextValue();
                if (parsed instanceof JSONObject) {
                    JSONObject o = (JSONObject) parsed;
                    message = firstNonEmpty(o, "msg", "message", "error_description", "error");
                    code = firstNonEmpty(o, "error_code", "code");
                }
            }
        } catch (Exception ignored) {
        }
        String low = message.toLowerCase(Locale.US);
        if (low.indexOf("invalid login credentials") >= 0) {
            return new ApiException(401, "auth.invalid", "Wrong username or password.");
        }
        if (low.indexOf("already been registered") >= 0 || low.indexOf("already exists") >= 0 || low.indexOf("user already registered") >= 0) {
            return new ApiException(409, "auth.email_taken", "An account with this email already exists.");
        }
        if (low.indexOf("database error saving new user") >= 0) {
            return new ApiException(409, "auth.username_taken", "That username is already taken.");
        }
        if (low.indexOf("password should be") >= 0) {
            return new ApiException(400, "auth.weak_password", "Password must be at least 6 characters.");
        }
        if (status == 429 || low.indexOf("rate limit") >= 0) {
            return new ApiException(429, "rate.limited", "Too many attempts. Try again in a few minutes.");
        }
        if (code.equals("42501") || low.indexOf("sign in to continue") >= 0) {
            return new ApiException(401, "auth.required", "Sign in to continue.");
        }
        if (message.length() == 0) message = "Server error (" + status + ")";
        return new ApiException(status, code, message);
    }

    private static String firstNonEmpty(JSONObject o, String a, String b, String c2, String d) {
        String[] keys = new String[]{a, b, c2, d};
        for (int i = 0; i < keys.length; i++) {
            if (o.isNull(keys[i])) continue;
            String v = o.optString(keys[i], "");
            if (v != null && v.length() > 0) return v;
        }
        return "";
    }

    private static String firstNonEmpty(JSONObject o, String a, String b) {
        return firstNonEmpty(o, a, b, "", "");
    }

    private static String readAll(InputStream is) throws Exception {
        if (is == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
        return new String(bos.toByteArray(), "UTF-8");
    }

    private static Object jsonValue(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.length() == 0 || "null".equals(t)) return null;
        try {
            return new JSONTokener(t).nextValue();
        } catch (Exception e) {
            return t;
        }
    }

    private static Object rpc(Context c, String token, String fn, JSONObject args) throws ApiException {
        Raw r = send(c, "POST", projectBase(c) + "/rest/v1/rpc/" + fn, (args == null ? new JSONObject() : args).toString(), token, null, null);
        return jsonValue(r.text);
    }

    private static JSONObject appState(Context c, String token) throws ApiException {
        Object v = rpc(c, token, "app_state", new JSONObject());
        return v instanceof JSONObject ? (JSONObject) v : new JSONObject();
    }

    /** Builds the payload shape the TRILORA Android screens already use. */
    private static JSONObject buildPayload(Context c, String token, String createdId) throws ApiException {
        JSONObject state = appState(c, token);
        try {
            JSONObject payload = new JSONObject();
            payload.put("ok", true);
            payload.put("state", state);
            String uid = state.optString("currentUserId", "");
            payload.put("currentUserId", uid);
            if (uid.length() > 0) {
                JSONArray users = state.optJSONArray("users");
                if (users != null) {
                    for (int i = 0; i < users.length(); i++) {
                        JSONObject u = users.optJSONObject(i);
                        if (u != null && uid.equals(u.optString("id", ""))) {
                            payload.put("user", u);
                            break;
                        }
                    }
                }
            }
            if (token != null && token.length() > 0) payload.put("token", token);
            if (createdId != null && createdId.length() > 0) payload.put("createdId", createdId);
            return payload;
        } catch (Exception e) {
            String msg = e.getMessage();
            throw new ApiException(0, "parse", msg == null ? "Parse error" : msg);
        }
    }

    // ------------------------------------------------------------------
    // Auth
    // ------------------------------------------------------------------

    private static JSONObject sessionPayload(Context c, String authText, String createdId) throws ApiException {
        Object parsed = jsonValue(authText);
        if (!(parsed instanceof JSONObject)) throw new ApiException(500, "auth.failed", "Unexpected sign-in response.");
        JSONObject auth = (JSONObject) parsed;
        String access = auth.optString("access_token", "");
        if (access.length() == 0) {
            JSONObject user = auth.optJSONObject("user");
            JSONArray identities = user == null ? null : user.optJSONArray("identities");
            if (identities != null && identities.length() == 0) {
                throw new ApiException(409, "auth.email_taken", "An account with this email already exists.");
            }
            throw new ApiException(400, "auth.confirm_email", "Check your email to confirm the account, then sign in.");
        }
        JSONObject payload = buildPayload(c, access, createdId);
        try {
            JSONObject user = payload.optJSONObject("user");
            JSONObject authUser = auth.optJSONObject("user");
            if (user != null && authUser != null && authUser.optString("email", "").length() > 0) {
                user.put("email", authUser.optString("email", ""));
            }
        } catch (Exception ignored) {
        }
        return payload;
    }

    private static JSONObject login(Context c, JSONObject body) throws ApiException {
        String identifier = body.optString("identifier", "").trim();
        String password = body.optString("password", "");
        if (identifier.length() == 0 || password.length() == 0) {
            throw new ApiException(401, "auth.invalid", "Wrong username or password.");
        }
        String email;
        if (identifier.indexOf('@') > 0) {
            email = identifier.toLowerCase(Locale.US);
        } else {
            try {
                JSONObject args = new JSONObject();
                args.put("p_identifier", identifier);
                Object ev = rpc(c, "", "resolve_login_email", args);
                if (!(ev instanceof String) || ((String) ev).length() == 0) {
                    throw new ApiException(401, "auth.invalid", "Wrong username or password.");
                }
                email = (String) ev;
            } catch (ApiException e) {
                throw e;
            } catch (Exception e) {
                throw new ApiException(401, "auth.invalid", "Wrong username or password.");
            }
        }
        try {
            JSONObject auth = new JSONObject();
            auth.put("email", email);
            auth.put("password", password);
            Raw r = send(c, "POST", projectBase(c) + "/auth/v1/token?grant_type=password", auth.toString(), "", null, null);
            return sessionPayload(c, r.text, null);
        } catch (ApiException e) {
            if (e.status >= 400 && e.status < 500) throw new ApiException(401, "auth.invalid", "Wrong username or password.");
            throw e;
        } catch (Exception e) {
            throw new ApiException(0, "parse", e.getMessage() == null ? "Sign-in failed." : e.getMessage());
        }
    }

    private static JSONObject signup(Context c, JSONObject body) throws ApiException {
        String username = body.optString("username", "").trim().toLowerCase(Locale.US);
        String name = body.optString("name", "").trim();
        if (name.length() == 0) name = username;
        String email = body.optString("email", "").trim().toLowerCase(Locale.US);
        String password = body.optString("password", "");
        if (username.length() < 3 || username.length() > 20 || !username.matches("[a-z0-9_]+")) {
            throw new ApiException(400, "auth.invalid_username", "Use 3-20 letters, numbers or underscores for the username.");
        }
        if (email.indexOf('@') < 1 || email.indexOf('.') < 0) {
            throw new ApiException(400, "auth.invalid_email", "Enter a valid email address.");
        }
        if (password.length() < 6) {
            throw new ApiException(400, "auth.weak_password", "Password must be at least 6 characters.");
        }
        try {
            Raw check = send(c, "GET", projectBase(c) + "/rest/v1/profiles?select=id&username=eq." + URLEncoder.encode(username, "UTF-8") + "&limit=1", null, "", null, null);
            Object existing = jsonValue(check.text);
            if (existing instanceof JSONArray && ((JSONArray) existing).length() > 0) {
                throw new ApiException(409, "auth.username_taken", "That username is already taken.");
            }
            JSONObject data = new JSONObject();
            data.put("username", username);
            data.put("name", name);
            JSONObject auth = new JSONObject();
            auth.put("email", email);
            auth.put("password", password);
            auth.put("data", data);
            Raw r = send(c, "POST", projectBase(c) + "/auth/v1/signup", auth.toString(), "", null, null);
            return sessionPayload(c, r.text, null);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(0, "parse", e.getMessage() == null ? "Sign-up failed." : e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Upload
    // ------------------------------------------------------------------

    private static String extensionFor(String mime) {
        if ("image/jpeg".equals(mime)) return "jpg";
        if ("image/png".equals(mime)) return "png";
        if ("image/webp".equals(mime)) return "webp";
        if ("image/gif".equals(mime)) return "gif";
        if ("audio/mpeg".equals(mime)) return "mp3";
        if ("audio/mp4".equals(mime)) return "m4a";
        if ("audio/ogg".equals(mime)) return "ogg";
        if ("audio/wav".equals(mime)) return "wav";
        if ("video/mp4".equals(mime)) return "mp4";
        if ("video/webm".equals(mime)) return "webm";
        return null;
    }

    private static JSONObject upload(Context c, String token, JSONObject input) throws ApiException {
        if (token == null || token.length() == 0) throw new ApiException(401, "auth.required", "Sign in to continue.");
        String base = projectBase(c);
        JSONObject state = appState(c, token);
        String uid = state.optString("currentUserId", "");
        if (uid.length() == 0) throw new ApiException(401, "auth.required", "Sign in to continue.");
        String type = input.optString("type", "video");
        String title = input.optString("title", "").trim();
        String desc = input.optString("description", "").trim();
        String category = input.optString("category", "funny");
        String subcategory = input.optString("subcategory", "");
        String mime = input.optString("mimeType", "image/jpeg");
        String fileName = input.optString("fileName", "file");
        String thumb = input.optString("thumb", "");
        int duration = input.optInt("duration", 0);
        String b64 = input.optString("fileBase64", "");
        if (title.length() == 0) throw new ApiException(400, "upload.title", "Title is required.");
        String fileUrl = "";
        if (b64.length() > 0) {
            int comma = b64.indexOf(',');
            if (comma >= 0) b64 = b64.substring(comma + 1);
            byte[] bytes;
            try {
                bytes = Base64.decode(b64, Base64.DEFAULT);
            } catch (Exception e) {
                throw new ApiException(400, "upload.base64", "The selected file is not valid.");
            }
            if (bytes.length == 0) throw new ApiException(400, "upload.empty", "The selected file is empty.");
            int uploadLimit = "video".equals(type) ? 200 * 1024 * 1024 : 6 * 1024 * 1024;
            if (bytes.length > uploadLimit) throw new ApiException(413, "upload.too_large", "The file is larger than the upload limit (" + (uploadLimit / (1024 * 1024)) + " MB).");
            String ext = extensionFor(mime);
            if (ext == null) throw new ApiException(415, "upload.type", "This file type is not supported.");
            String safe = fileName.replaceAll("[^a-zA-Z0-9_-]", "");
            if (safe.length() > 24) safe = safe.substring(0, 24);
            if (safe.length() == 0) safe = "file";
            String objectPath = uid + "/" + Long.toString(System.currentTimeMillis(), 36) + "-" + Integer.toString((int) (Math.random() * 0xFFFFFF), 36) + "-" + safe + "." + ext;
            send(c, "POST", base + "/storage/v1/object/trilora-media/" + objectPath, null, token, bytes, mime);
            fileUrl = base + "/storage/v1/object/public/trilora-media/" + objectPath;
        }
        if (thumb.length() == 0 && "image".equals(type)) thumb = fileUrl;
        if (thumb.length() == 0) thumb = "/images/mp3-thumbnail.jpg";
        try {
            JSONObject args = new JSONObject();
            args.put("p_type", type);
            args.put("p_title", title);
            args.put("p_description", desc);
            args.put("p_category", category);
            args.put("p_subcategory", subcategory);
            args.put("p_thumb", thumb);
            args.put("p_file_url", fileUrl);
            args.put("p_mime_type", mime);
            args.put("p_duration", duration);
            Object created = rpc(c, token, "trilora_register_media", args);
            String id = created instanceof String ? (String) created : "";
            return buildPayload(c, token, id);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            String msg = e.getMessage();
            throw new ApiException(0, "parse", msg == null ? "Upload failed." : msg);
        }
    }

    // ------------------------------------------------------------------
    // Releases
    // ------------------------------------------------------------------

    private static JSONObject releaseEntry(JSONObject row) throws Exception {
        JSONObject e = new JSONObject();
        e.put("platform", row.optString("platform", ""));
        e.put("name", row.optString("name", ""));
        e.put("version", row.optString("version", ""));
        e.put("fileName", row.isNull("file_name") ? "" : row.optString("file_name", ""));
        String dl = row.isNull("download_url") ? "" : row.optString("download_url", "");
        e.put("url", dl);
        e.put("downloadUrl", dl);
        e.put("minOs", row.optString("min_os", ""));
        e.put("releasedAt", row.isNull("released_at") ? "" : row.optString("released_at", ""));
        e.put("sizeBytes", row.isNull("size_bytes") ? 0 : row.optLong("size_bytes", 0));
        e.put("sha256", row.isNull("sha256") ? "" : row.optString("sha256", ""));
        e.put("available", row.optBoolean("available", false));
        e.put("instructions", row.optJSONArray("instructions") == null ? new JSONArray() : row.optJSONArray("instructions"));
        e.put("notes", row.optJSONArray("notes") == null ? new JSONArray() : row.optJSONArray("notes"));
        if (!row.isNull("source_url")) e.put("sourceUrl", row.optString("source_url", ""));
        if (!row.isNull("reason")) e.put("reason", row.optString("reason", ""));
        e.put("packageId", "ro.trilora.mobile");
        return e;
    }

    private static JSONObject releases(Context c) throws ApiException {
        try {
            Raw r = send(c, "GET", projectBase(c) + "/rest/v1/app_releases?select=*&order=released_at.desc.nullslast", null, "", null, null);
            Object v = jsonValue(r.text);
            JSONArray rows = v instanceof JSONArray ? (JSONArray) v : new JSONArray();
            JSONObject payload = new JSONObject();
            payload.put("ok", true);
            payload.put("updatedAt", "");
            JSONObject android = null;
            JSONObject ios = null;
            Map<String, JSONObject> historyMap = new LinkedHashMap<String, JSONObject>();
            List<String> order = new ArrayList<String>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) continue;
                JSONObject entry = releaseEntry(row);
                String platform = entry.optString("platform", "");
                if ("android".equals(platform) && android == null) android = entry;
                if ("ios".equals(platform) && ios == null) ios = entry;
                String version = entry.optString("version", "");
                JSONObject h = historyMap.get(version);
                if (h == null) {
                    h = new JSONObject();
                    JSONArray platforms = new JSONArray();
                    JSONArray notes = new JSONArray();
                    h.put("version", version);
                    h.put("releasedAt", entry.optString("releasedAt", ""));
                    h.put("platforms", platforms);
                    h.put("notes", notes);
                    historyMap.put(version, h);
                    order.add(version);
                }
                JSONArray platforms = h.optJSONArray("platforms");
                String label = "android".equals(platform) ? "Android" : ("ios".equals(platform) ? "iOS" : platform);
                boolean has = false;
                for (int p = 0; p < platforms.length(); p++) if (label.equals(platforms.optString(p, ""))) has = true;
                if (!has) platforms.put(label);
                String released = entry.optString("releasedAt", "");
                if (released.length() > 0 && released.compareTo(h.optString("releasedAt", "")) > 0) h.put("releasedAt", released);
                JSONArray notes = h.optJSONArray("notes");
                JSONArray entryNotes = entry.optJSONArray("notes");
                for (int n = 0; entryNotes != null && n < entryNotes.length(); n++) {
                    String note = entryNotes.optString(n, "");
                    boolean dup = false;
                    for (int k = 0; k < notes.length(); k++) if (note.equals(notes.optString(k, ""))) dup = true;
                    if (!dup && note.length() > 0) notes.put(note);
                }
            }
            JSONArray history = new JSONArray();
            for (int i = 0; i < order.size(); i++) history.put(historyMap.get(order.get(i)));
            payload.put("android", android == null ? JSONObject.NULL : android);
            payload.put("ios", ios == null ? JSONObject.NULL : ios);
            payload.put("history", history);
            return payload;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            String msg = e.getMessage();
            throw new ApiException(0, "parse", msg == null ? "Release data failed." : msg);
        }
    }

    // ------------------------------------------------------------------
    // TRILORA gateway: profile music (Spotify / Deezer previews)
    // ------------------------------------------------------------------

    /** Calls the TRILORA gateway function (the same one the TV apps use). */
    private static JSONObject gateway(Context c, String method, String query, JSONObject body, String token) throws ApiException {
        String url = projectBase(c) + "/functions/v1/trilora-tv?" + query;
        Raw r = send(c, method, url, body == null ? null : body.toString(), token == null ? "" : token, null, null);
        Object v = jsonValue(r.text);
        if (v instanceof JSONObject) return (JSONObject) v;
        throw new ApiException(500, "gateway", "Unexpected gateway response.");
    }

    /** Searches Deezer (or resolves a Spotify / Deezer link) for a free 30-second preview. */
    public static JSONObject musicSearch(Context c, String query) throws ApiException {
        String q = query == null ? "" : query.trim();
        try {
            if (q.startsWith("http://") || q.startsWith("https://") || q.startsWith("spotify:")) {
                return gateway(c, "GET", "action=music&url=" + URLEncoder.encode(q, "UTF-8"), null, "");
            }
            return gateway(c, "GET", "action=music&q=" + URLEncoder.encode(q, "UTF-8"), null, "");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(0, "music", "Search failed.");
        }
    }

    /** Resolves a fresh 30-second preview URL for a stored profile song. Returns "" when none is found. */
    public static String musicPreviewUrl(Context c, JSONObject music) {
        if (music == null) return "";
        try {
            String stored = Ui.s(music, "previewUrl");
            if (stored.length() > 0) return stored;
            String deezerId = Ui.s(music, "deezerId");
            String query;
            if (deezerId.length() > 0 && !"0".equals(deezerId)) {
                query = "action=music&id=" + URLEncoder.encode(deezerId, "UTF-8");
            } else {
                String link = Ui.s(music, "url");
                if (link.length() > 0) query = "action=music&url=" + URLEncoder.encode(link, "UTF-8");
                else query = "action=music&q=" + URLEncoder.encode((Ui.s(music, "title") + " " + Ui.s(music, "artist")).trim(), "UTF-8");
            }
            JSONObject res = gateway(c, "GET", query, null, "");
            JSONObject track = res.optJSONObject("track");
            if (track == null) return "";
            return Ui.s(track, "previewUrl");
        } catch (Exception e) {
            return "";
        }
    }

    /** Saves or removes the profile song of the signed-in member. */
    public static JSONObject setProfileMusic(Context c, String token, JSONObject music) throws ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("music", music == null ? JSONObject.NULL : music);
        } catch (Exception e) {
            throw new ApiException(400, "music", "Invalid music data.");
        }
        return gateway(c, "POST", "action=setmusic", body, token);
    }

    // ------------------------------------------------------------------
    // Expansion helpers: favorites, playlists, radio admin and library admin
    // ------------------------------------------------------------------
    private static JSONObject rpcPayload(Context c, String fn, JSONObject args) throws ApiException {
        String token = Prefs.token(c);
        if (token.length() == 0) throw new ApiException(401, "auth.required", "Sign in required.");
        rpc(c, token, fn, args == null ? new JSONObject() : args);
        return buildPayload(c, token, null);
    }

    private static JSONObject args(Object... pairs) {
        JSONObject a = new JSONObject();
        try {
            for (int i = 0; i + 1 < pairs.length; i += 2) {
                Object v = pairs[i + 1];
                if (v == null) a.put(String.valueOf(pairs[i]), JSONObject.NULL);
                else a.put(String.valueOf(pairs[i]), v);
            }
        } catch (Exception ignored) {
        }
        return a;
    }

    public static JSONObject toggleFavorite(Context c, String entityType, String entityId) throws ApiException {
        return rpcPayload(c, "trilora_toggle_favorite", args("p_entity_type", entityType, "p_entity_id", entityId));
    }

    public static JSONObject createPlaylist(Context c, String kind, String title, String description, String visibility, String coverUrl) throws ApiException {
        return rpcPayload(c, "trilora_create_playlist", args(
            "p_kind", kind, "p_title", title, "p_description", description == null ? "" : description,
            "p_visibility", visibility, "p_cover_url", coverUrl == null ? "" : coverUrl));
    }

    public static JSONObject updatePlaylist(Context c, String id, String title, String description, String visibility, String coverUrl) throws ApiException {
        return rpcPayload(c, "trilora_update_playlist", args(
            "p_playlist_id", id, "p_title", title, "p_description", description,
            "p_visibility", visibility, "p_cover_url", coverUrl));
    }

    public static JSONObject deletePlaylist(Context c, String id) throws ApiException {
        return rpcPayload(c, "trilora_delete_playlist", args("p_playlist_id", id));
    }

    public static JSONObject playlistAddItem(Context c, String playlistId, String mediaId) throws ApiException {
        return rpcPayload(c, "trilora_playlist_add_item", args("p_playlist_id", playlistId, "p_media_id", mediaId));
    }

    public static JSONObject playlistRemoveItem(Context c, String playlistId, String mediaId) throws ApiException {
        return rpcPayload(c, "trilora_playlist_remove_item", args("p_playlist_id", playlistId, "p_media_id", mediaId));
    }

    public static JSONObject playlistReorder(Context c, String playlistId, JSONArray mediaIds) throws ApiException {
        return rpcPayload(c, "trilora_playlist_reorder", args("p_playlist_id", playlistId, "p_media_ids", mediaIds));
    }

    public static JSONObject togglePlaylistFollow(Context c, String playlistId) throws ApiException {
        return rpcPayload(c, "trilora_toggle_playlist_follow", args("p_playlist_id", playlistId));
    }

    public static JSONObject setPlaylistSettings(Context c, String playlistId, Boolean shuffle, Boolean pinned) throws ApiException {
        return rpcPayload(c, "trilora_set_playlist_settings", args("p_playlist_id", playlistId, "p_shuffle", shuffle, "p_pinned", pinned));
    }

    public static JSONObject adminSaveGenre(Context c, String slug, String nameEn, String nameRo, String descEn, String descRo, String groupKey, String icon, int sortOrder, boolean active) throws ApiException {
        return rpcPayload(c, "trilora_admin_save_genre", args(
            "p_slug", slug, "p_name_en", nameEn, "p_name_ro", nameRo, "p_desc_en", descEn, "p_desc_ro", descRo,
            "p_group_key", groupKey, "p_icon", icon, "p_sort_order", Integer.valueOf(sortOrder), "p_active", Boolean.valueOf(active)));
    }

    public static JSONObject adminDeleteGenre(Context c, String slug) throws ApiException {
        return rpcPayload(c, "trilora_admin_delete_genre", args("p_slug", slug));
    }

    public static JSONObject adminSaveStation(Context c, String slug, String nameEn, String nameRo, String genreSlug, String descEn, String descRo, String artworkUrl, int sortOrder, boolean active) throws ApiException {
        return rpcPayload(c, "trilora_admin_save_station", args(
            "p_slug", slug, "p_name_en", nameEn, "p_name_ro", nameRo, "p_genre_slug", genreSlug.length() == 0 ? null : genreSlug,
            "p_desc_en", descEn, "p_desc_ro", descRo, "p_artwork_url", artworkUrl,
            "p_sort_order", Integer.valueOf(sortOrder), "p_active", Boolean.valueOf(active)));
    }

    public static JSONObject adminDeleteStation(Context c, String slug) throws ApiException {
        return rpcPayload(c, "trilora_admin_delete_station", args("p_slug", slug));
    }

    public static JSONObject adminAddRadioTrack(Context c, String stationId, String title, String artist, String album, String artworkUrl, String audioUrl, int duration) throws ApiException {
        return rpcPayload(c, "trilora_admin_add_radio_track", args(
            "p_station_id", stationId, "p_title", title, "p_artist", artist, "p_album", album,
            "p_artwork_url", artworkUrl, "p_audio_url", audioUrl, "p_duration", Integer.valueOf(duration)));
    }

    public static JSONObject adminRemoveRadioTrack(Context c, String trackId) throws ApiException {
        return rpcPayload(c, "trilora_admin_remove_radio_track", args("p_track_id", trackId));
    }

    // ------------------------------------------------------------------
    // Messaging helpers (TRILORA action RPCs)
    // ------------------------------------------------------------------
    public static JSONObject sendMessage(Context c, String token, String recipientUsername, String text) throws ApiException {
        JSONObject a = new JSONObject();
        try {
            a.put("p_recipient_username", recipientUsername == null ? "" : recipientUsername);
            a.put("p_text", text == null ? "" : text);
        } catch (Exception ignored) {
        }
        rpc(c, token, "trilora_send_message", a);
        return buildPayload(c, token, null);
    }

    public static void markConversationRead(Context c, String token, String otherUsername) throws ApiException {
        JSONObject a = new JSONObject();
        try {
            a.put("p_other_username", otherUsername == null ? "" : otherUsername);
        } catch (Exception ignored) {
        }
        rpc(c, token, "trilora_mark_conversation_read", a);
    }

    // ------------------------------------------------------------------
    // Route adapter: same paths the TRILORA screens use, backed by Supabase
    // ------------------------------------------------------------------

    private static JSONObject request(Context c, String method, String path, JSONObject body, String token) throws ApiException {
        String base = projectBase(c);
        String p = path == null ? "" : path;
        int q = p.indexOf('?');
        if (q >= 0) p = p.substring(0, q);
        while (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        String[] seg = p.split("/");
        JSONObject input = body == null ? new JSONObject() : body;
        try {
            if ("/auth/login".equals(p)) return login(c, input);
            if ("/auth/register".equals(p)) return signup(c, input);
            if ("/auth/demo".equals(p)) {
                throw new ApiException(403, "auth.demo_disabled", "Demo login is not available. Create an account or sign in.");
            }
            if ("/auth/logout".equals(p)) {
                if (token != null && token.length() > 0) {
                    try {
                        send(c, "POST", base + "/auth/v1/logout", "{}", token, null, null);
                    } catch (ApiException ignored) {
                    }
                }
                JSONObject ok = new JSONObject();
                ok.put("ok", true);
                return ok;
            }
            if ("/bootstrap".equals(p)) return buildPayload(c, token, null);
            if ("/releases".equals(p)) return releases(c);
            if ("/media".equals(p) && "POST".equals(method)) return upload(c, token, input);

            if ("POST".equals(method) && seg.length == 4 && "media".equals(seg[1]) && "like".equals(seg[3])) {
                JSONObject a = new JSONObject();
                a.put("p_media_id", seg[2]);
                rpc(c, token, "trilora_toggle_media_like", a);
                return buildPayload(c, token, null);
            }
            if ("POST".equals(method) && seg.length == 4 && "media".equals(seg[1]) && "comments".equals(seg[3])) {
                JSONObject a = new JSONObject();
                a.put("p_media_id", seg[2]);
                a.put("p_text", input.optString("text", ""));
                rpc(c, token, "trilora_add_comment", a);
                return buildPayload(c, token, null);
            }
            if ("POST".equals(method) && seg.length == 4 && "users".equals(seg[1]) && "follow".equals(seg[3])) {
                String username = URLDecoder.decode(seg[2], "UTF-8");
                JSONObject a = new JSONObject();
                a.put("p_username", username);
                rpc(c, token, "trilora_toggle_follow", a);
                return buildPayload(c, token, null);
            }
            throw new ApiException(404, "route.not_found", "Unknown TRILORA API route: " + method + " " + p);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            String msg = e.getMessage();
            throw new ApiException(0, "parse", msg == null ? "Request failed." : msg);
        }
    }
}
