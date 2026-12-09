package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * One dictionary entry (DictionaryEntryScreen.tsx), a paragraph per list row:
 * the headword and its "(Estera 1 : 10)", a rule, the text at the reader's
 * A+ / A- size, then "Jereo koa". A Bible ref opens its verses in a sheet
 * with "Vakio" into the reader; "Jereo X" opens entry X on top of this one.
 */
public class DictionaryEntryActivity extends Activity {
    private static final Pattern NOT_BLANK = Pattern.compile(BibleRefs.NOT_S);

    private Palette p;
    private int id, bodySize, bodyLine, link, accent, accentInk;
    private boolean jesoa;
    private FrameLayout body;
    private Dictionary.Finder finder;
    private Map<String, Integer> sizes;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        id = getIntent().getIntExtra("id", 0);
        jesoa = "jesoa".equals(getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("jesus_name", "jesosy"));
        // Body text at the reader's A+ / A- size and line spacing, so an entry reads like the Bible next to it.
        bodySize = Math.round(18 * Palette.fontScale(this));
        bodyLine = Math.round(bodySize * 1.3f) + 3;
        link = Palette.readableAccent(p.accent, p.backgroundPrimary);
        accent = p.navBackground; // primaryColor ?? navBackground
        accentInk = Palette.readableAccent(accent, p.backgroundPrimary);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Diksionera", null));
        body = new FrameLayout(this);
        body.addView(spinner(), spinnerParams());
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);

        new Background().later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                String[] entry = DictionaryStore.entry(DictionaryEntryActivity.this, id);
                if (entry == null) return null;
                finder = DictionaryStore.finder(DictionaryEntryActivity.this);
                sizes = DictionaryStore.chapterSizes(DictionaryEntryActivity.this);
                List<List<BibleRefs.Segment>> paragraphs = new ArrayList<List<BibleRefs.Segment>>();
                List<String> texts = new ArrayList<String>();
                for (String par : entry[1].split("\n", -1)) {
                    if (!NOT_BLANK.matcher(par).find()) continue;
                    texts.add(par);
                    paragraphs.add(Dictionary.parseParagraph(par, finder));
                }
                List<Dictionary.Word> seeAlso = new ArrayList<Dictionary.Word>();
                for (Integer other : Dictionary.linkedEntries(paragraphs, id)) {
                    Dictionary.Word w = DictionaryStore.word(DictionaryEntryActivity.this, other.intValue());
                    if (w != null) seeAlso.add(w);
                }
                Dictionary.Word head = Dictionary.index(new int[]{id}, new String[]{entry[0]}).get(0);
                return new Object[]{head, texts, paragraphs, seeAlso};
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                body.removeAllViews();
                if (result == null) {
                    TextView t = Ui.centered(DictionaryEntryActivity.this, "Tsy nahitana valiny", 15, p.textSecondary, false);
                    t.setPadding(Ui.dp(DictionaryEntryActivity.this, 24), Ui.dp(DictionaryEntryActivity.this, 24),
                            Ui.dp(DictionaryEntryActivity.this, 24), Ui.dp(DictionaryEntryActivity.this, 24));
                    body.addView(t);
                    return;
                }
                Object[] r = (Object[]) result;
                Dictionary.Word head = (Dictionary.Word) r[0];
                // Into the list's "recent" row.
                DictionaryStore.addRecent(DictionaryEntryActivity.this, head.word);
                showEntry(head, (List<String>) r[1], (List<List<BibleRefs.Segment>>) r[2], (List<Dictionary.Word>) r[3]);
            }
        }, 0);
    }

    private View spinner() {
        ProgressBar spin = new ProgressBar(this);
        if (Build.VERSION.SDK_INT >= 21) {
            spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.textSecondary));
        }
        return spin;
    }

    private FrameLayout.LayoutParams spinnerParams() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        lp.topMargin = Ui.dp(this, 32);
        return lp;
    }

    private void showEntry(Dictionary.Word head, final List<String> texts,
                           final List<List<BibleRefs.Segment>> paragraphs, List<Dictionary.Word> seeAlso) {
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setCacheColorHint(p.backgroundPrimary);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        list.setItemsCanFocus(true);
        list.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 24));
        list.setClipToPadding(false);
        list.addHeaderView(headView(head), null, false);
        if (!seeAlso.isEmpty()) list.addFooterView(seeAlsoView(seeAlso), null, false);
        list.setAdapter(new BaseAdapter() {
            public int getCount() {
                return paragraphs.size();
            }

            public Object getItem(int i) {
                return paragraphs.get(i);
            }

            public long getItemId(int i) {
                return i;
            }

            @Override
            public boolean areAllItemsEnabled() {
                return false;
            }

            @Override
            public boolean isEnabled(int i) {
                return false;
            }

            public View getView(int i, View old, ViewGroup parent) {
                TextView t = old instanceof TextView ? (TextView) old : paragraphView();
                t.setText(linked(texts.get(i), paragraphs.get(i)));
                return t;
            }
        });
        body.addView(list);
    }

    private TextView paragraphView() {
        TextView t = Ui.text(this, "", bodySize, p.textPrimary, false);
        Ui.lineHeight(t, bodyLine);
        t.setPadding(0, 0, 0, Ui.dp(this, 14));
        t.setMovementMethod(LinkMovementMethod.getInstance());
        t.setHighlightColor(0);
        return t;
    }

    /** The headword (1.5 x the body, heavy, the accent's ink), its detail with refs, and a 44 x 3 rule. */
    private View headView(Dictionary.Word head) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4));
        TextView main = Ui.text(this, head.main, Math.round(bodySize * 1.5f), accentInk, true);
        if (Build.VERSION.SDK_INT >= 21) main.setLetterSpacing(0.3f / Math.round(bodySize * 1.5f));
        box.addView(main);
        if (head.detail.length() > 0) {
            // "(Estera 1 : 10)" opens its verse like the refs below.
            TextView detail = Ui.text(this, "", bodySize - 1, p.textSecondary, false);
            Ui.lineHeight(detail, bodyLine - 1);
            detail.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            detail.setText(linked(head.detail, Dictionary.parseParagraph(head.detail, finder)));
            detail.setMovementMethod(LinkMovementMethod.getInstance());
            detail.setHighlightColor(0);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            dl.topMargin = Ui.dp(this, 4);
            box.addView(detail, dl);
        }
        View rule = new View(this);
        rule.setBackgroundDrawable(Ui.rounded(this, accent, 2, 0));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 3));
        rl.topMargin = Ui.dp(this, 14);
        rl.bottomMargin = Ui.dp(this, 18);
        box.addView(rule, rl);
        return box;
    }

    /** "Jereo koa": the linked entries as chips with a border in the link colour. */
    private View seeAlsoView(List<Dictionary.Word> words) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        View rule = new View(this);
        rule.setBackgroundColor(p.divider);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1);
        hl.topMargin = Ui.dp(this, 12);
        hl.bottomMargin = Ui.dp(this, 14);
        box.addView(rule, hl);
        TextView title = Ui.text(this, "Jereo koa", 13, p.textSecondary, true);
        if (Build.VERSION.SDK_INT >= 21) title.setLetterSpacing(0.4f / 13);
        box.addView(title);
        Flow chips = new Flow(this, 8);
        for (final Dictionary.Word w : words) {
            TextView chip = Ui.centered(this, w.main, 15, link, true);
            chip.setMinHeight(Ui.dp(this, 40));
            chip.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            chip.setBackgroundDrawable(Ui.rounded(this, 0, 20, link));
            Ui.dimWhenPressed(chip);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openEntry(w.id);
                }
            });
            chips.addView(chip);
        }
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.topMargin = Ui.dp(this, 10);
        box.addView(chips, cl);
        return box;
    }

    /** renderSegment: links (bold, link colour) for "Jereo X" and for refs MG1865 has; the rest plain. */
    private CharSequence linked(String text, List<BibleRefs.Segment> segments) {
        SpannableStringBuilder s = new SpannableStringBuilder(text);
        for (BibleRefs.Segment g : segments) {
            ClickableSpan click = null;
            if (g.kind == 'e') {
                final int entry = g.entryId;
                click = new Link() {
                    public void onClick(View v) {
                        openEntry(entry);
                    }
                };
            } else if (g.kind == 'r') {
                final int[] range = Dictionary.resolveRef(g, sizes);
                if (range == null) continue;
                final int bookId = g.bookId, chapter = g.chapter;
                click = new Link() {
                    public void onClick(View v) {
                        openRef(bookId, chapter, range[0], range[1]);
                    }
                };
            }
            if (click == null) continue;
            s.setSpan(click, g.start, g.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), g.start, g.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }

    /** A link in the link colour, not underlined (RN Text onPress). */
    private abstract class Link extends ClickableSpan {
        @Override
        public void updateDrawState(TextPaint ds) {
            ds.setColor(link);
            ds.setUnderlineText(false);
        }
    }

    private void openEntry(int other) {
        startActivity(new Intent(this, DictionaryEntryActivity.class).putExtra("id", other));
    }

    /** The cited verses in a sheet: "Hidio", or "Vakio" to read them in the reader. */
    private void openRef(final int bookId, final int chapter, final int from, final int to) {
        final SheetDialog sheet = SheetDialog.show(this, Dictionary.formatRef(Dictionary.bookName(bookId), chapter, from, to),
                spinnerBox(), "Hidio", "Vakio", new Runnable() {
                    public void run() {
                        // navigate('Home', {selectedVerse, selectedVerseEnd}): the reader on that range.
                        startActivity(new Intent(DictionaryEntryActivity.this, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                .putExtra("readBook", bookId).putExtra("readChapter", chapter)
                                .putExtra("readFrom", from).putExtra("readTo", to));
                    }
                }, null);
        new Background().later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                return DictionaryStore.passage(DictionaryEntryActivity.this, bookId, chapter, from, to);
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                if (!sheet.showing()) return;
                if (result == null) {
                    sheet.dismiss();
                    return;
                }
                sheet.setContent(passageView((List<Object[]>) result));
            }
        }, 0);
    }

    private View spinnerBox() {
        FrameLayout f = new FrameLayout(this);
        f.addView(spinner(), spinnerParams());
        f.setPadding(0, 0, 0, Ui.dp(this, 32));
        return f;
    }

    /** The verses, 20 / 16 in: the number bold in the verse colour, the text as the reader shows Jesosy / Jesoa. */
    private View passageView(List<Object[]> verses) {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalFadingEdgeEnabled(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16));
        for (Object[] v : verses) {
            SpannableStringBuilder s = new SpannableStringBuilder();
            String number = v[0] + " ";
            s.append(number);
            s.setSpan(new StyleSpan(Typeface.BOLD), 0, number.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(p.verseNumber), 0, number.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.append(Ui.jesusName((String) v[1], jesoa));
            TextView t = Ui.text(this, s, bodySize, p.textPrimary, false);
            Ui.lineHeight(t, bodyLine);
            t.setPadding(0, 0, 0, Ui.dp(this, 8));
            box.addView(t);
        }
        scroll.addView(box);
        return scroll;
    }
}
