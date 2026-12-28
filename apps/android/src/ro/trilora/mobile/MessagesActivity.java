package ro.trilora.mobile;

import android.app.Activity;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class MessagesActivity extends Activity {
    private ListView list;
    private EditText etRecipient;
    private EditText etText;
    private List<String> rows = new ArrayList<String>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_messages);
        list = (ListView) findViewById(R.id.list_messages);
        etRecipient = (EditText) findViewById(R.id.et_recipient);
        etText = (EditText) findViewById(R.id.et_text);
        Button send = (Button) findViewById(R.id.btn_send);
        Button back = (Button) findViewById(R.id.btn_back);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        send.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { send(); }
        });
        refresh();
    }

    private void refresh() {
        rows.clear();
        JSONArray a = AppData.messages();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m == null) continue;
            String from = Ui.s(m, "senderUsername");
            String to = Ui.s(m, "recipientUsername");
            String text = Ui.s(m, "text");
            rows.add(from + " -> " + to + ": " + text);
        }
        if (rows.isEmpty()) rows.add("No messages yet.");
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, rows));
    }

    private void send() {
        final String recipient = etRecipient.getText().toString().trim();
        final String text = etText.getText().toString().trim();
        if (recipient.length() == 0 || text.length() == 0) {
            Toast.makeText(this, "Write a recipient and a message.", Toast.LENGTH_SHORT).show();
            return;
        }
        final String token = Prefs.token(this);
        if (token.length() == 0) {
            Toast.makeText(this, "Sign in first.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AsyncTask<Void, Void, Object[]>() {
            protected Object[] doInBackground(Void... params) {
                try {
                    return new Object[]{Api.sendMessage(MessagesActivity.this, token, recipient, text), null};
                } catch (Exception e) {
                    return new Object[]{null, e};
                }
            }
            protected void onPostExecute(Object[] result) {
                if (result[0] != null) {
                    AppData.apply((JSONObject) result[0], MessagesActivity.this);
                    etText.setText("");
                    refresh();
                    Toast.makeText(MessagesActivity.this, "Sent.", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MessagesActivity.this, "Could not send.", Toast.LENGTH_SHORT).show();
                }
            }
        }.execute();
    }
}