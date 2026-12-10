package com.ebaiboly.ancien;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * "Tatero", from "Misy diso?" (ReportIssueModal.tsx): the text in question with
 * its reference, a comment, "?" for what is sent. A screen of its own over the
 * reader: a text field in a popup can't paste on old phones. Before Android
 * 4.1 the app has no network, so the person's own SMS or e-mail carries it.
 */
public class ReportActivity extends Activity {
    private static final String NOTE = "Rehefa mandefa ianao dia alefa ny tondro, ny lahatsoratra miseho, ary ny"
            + " fanamarihanao mba hanitsiana ny lesoka. Tsy misy angona momba ny toerana (localisation) angonina.";
    private Palette p;
    private EditText comment;
    private View send;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        FrameLayout veil = new FrameLayout(this);
        veil.setBackgroundColor(0x66000000);
        if (Build.VERSION.SDK_INT >= 14) veil.setFitsSystemWindows(true);
        FrameLayout room = new FrameLayout(this);
        room.setPadding(Ui.dp(this, 28), Ui.dp(this, 24), Ui.dp(this, 28), Ui.dp(this, 24));
        room.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 16, 0));
        card.addView(header());
        card.addView(hairline());
        ScrollView sv = new ScrollView(this);
        sv.setVerticalFadingEdgeEnabled(false);
        sv.addView(body());
        // Shrinks between the header and the footer when the keyboard takes the room.
        card.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        card.addView(hairline());
        card.addView(footer());
        room.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
        veil.addView(room);
        setContentView(veil);
        refresh();
    }

    private View hairline() {
        View v = new View(this);
        v.setBackgroundColor(p.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
        return v;
    }

    private View header() {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        h.addView(Ui.text(this, "Tatero", 18, p.textPrimary, true));
        TextView info = Ui.centered(this, "?", 15, p.accent, true);
        info.setBackgroundDrawable(Ui.rounded(this, 0, 13, p.accent));
        FrameLayout box = new FrameLayout(this);
        box.addView(info, new FrameLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26), Gravity.CENTER));
        box.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                TextView note = Ui.text(ReportActivity.this, NOTE, 15, p.textPrimary, false);
                Ui.lineHeight(note, 22);
                note.setPadding(Ui.dp(ReportActivity.this, 20), 0, Ui.dp(ReportActivity.this, 20),
                        Ui.dp(ReportActivity.this, 20));
                SheetDialog.show(ReportActivity.this, null, note, null, null);
            }
        });
        h.addView(box, new LinearLayout.LayoutParams(Ui.dp(this, 46), Ui.dp(this, 44)));
        h.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView close = Ui.centered(this, "×", 28, p.textSecondary, false);
        close.setContentDescription("Hidio");
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        h.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        return h;
    }

    private View body() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        // The text quoted, a bar of the accent on its left, the reference under it.
        LinearLayout quote = new LinearLayout(this) {
            private final Paint bar = new Paint();

            @Override
            protected void dispatchDraw(Canvas c) {
                bar.setColor(p.accent);
                c.drawRect(0, 0, Ui.dp(ReportActivity.this, 3), getHeight(), bar);
                super.dispatchDraw(c);
            }
        };
        quote.setOrientation(LinearLayout.VERTICAL);
        quote.setPadding(Ui.dp(this, 15), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        quote.setBackgroundDrawable(Ui.rounded(this, p.readerBackground, 8, 0));
        TextView text = Ui.text(this, getIntent().getStringExtra("text"), 15, p.textPrimary, false);
        Ui.lineHeight(text, 22);
        text.setMaxLines(8);
        text.setEllipsize(TextUtils.TruncateAt.END);
        quote.addView(text);
        TextView ref = Ui.text(this, getIntent().getStringExtra("reference"), 14, p.accent, true);
        ref.setPadding(0, Ui.dp(this, 8), 0, 0);
        quote.addView(ref);
        b.addView(quote);

        TextView label = Ui.text(this, "Fanamarihana", 13, p.textSecondary, true);
        label.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 6));
        b.addView(label);
        comment = new EditText(this);
        comment.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        comment.setHint("Farito ny olana tokony ahitsy...");
        comment.setHintTextColor(p.textSecondary);
        comment.setTextColor(p.textPrimary);
        comment.setTextSize(16);
        comment.setGravity(Gravity.TOP);
        comment.setMinHeight(Ui.dp(this, 110));
        // The server refuses a longer one, and the report with it.
        comment.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        comment.setBackgroundDrawable(Ui.rounded(this, p.readerBackground, 10, p.divider));
        comment.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        comment.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                refresh();
            }
        });
        b.addView(comment, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    private View footer() {
        LinearLayout f = new LinearLayout(this);
        f.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        f.addView(SheetDialog.button(this, p, "Ajanony", new Runnable() {
            public void run() {
                finish();
            }
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        send = SheetDialog.filled(this, p, "Alefa", new Runnable() {
            public void run() {
                if (words().length() > 0) submit();
            }
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        sl.leftMargin = Ui.dp(this, 12);
        f.addView(send, sl);
        return f;
    }

    private String words() {
        return comment.getText().toString().trim();
    }

    /** "Alefa" waits for a comment. */
    private void refresh() {
        if (send == null) return;
        boolean ready = words().length() > 0;
        send.setEnabled(ready);
        AlphaAnimation a = new AlphaAnimation(ready ? 1 : 0.4f, ready ? 1 : 0.4f);
        a.setFillAfter(true);
        send.startAnimation(a);
    }

    private void submit() {
        Intent i = getIntent();
        final String reference = i.getStringExtra("reference"), text = i.getStringExtra("text"),
                said = comment.getText().toString();
        if (Net.available()) {
            Reports.submit(this, i.getStringExtra("type"), reference, text, said);
            finish();
            return;
        }
        final String message = reference + "\n" + text + "\n\n" + said;
        new AlertDialog.Builder(this).setItems(new String[]{"SMS", "E-mail"}, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                Intent out = which == 0 ? new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + AboutActivity.PHONE))
                        .putExtra("sms_body", message) : new Intent(Intent.ACTION_SEND).setType("message/rfc822")
                        .putExtra(Intent.EXTRA_EMAIL, new String[]{AboutActivity.EMAIL})
                        .putExtra(Intent.EXTRA_SUBJECT, "e-Baiboly: " + reference).putExtra(Intent.EXTRA_TEXT, message);
                try {
                    startActivity(out);
                    finish();
                } catch (ActivityNotFoundException e) {
                    // no such app: the other choice is still there
                }
            }
        }).show();
    }
}
