package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Fanekem-pinoana, the creeds (MiscScreen.tsx): numbered cards; one opens its
 * text (FanekemDetailsScreen.tsx), "Amena" set apart, and the witnesses'
 * creed laid out as leader and congregation (VavolombelonaContent.tsx).
 * Started with an "item" extra, it shows that creed.
 */
public class MiscActivity extends Activity {
    private static final String LAHARANA_1_APOSTOLIKA =
            "Mino an'Andriamanitra Ray Tsitoha, Mpanao ny lanitra sy ny tany aho.\n\nAry mino an'i Jesoa Kristy Zananilahy Tokana Tompontsika, izay notorontoronina tamin'ny Fanahy Masina, naterak'i Maria Virjiny, nijaly raha nanapaka i Pontio Pilato, nohomboana tamin'ny hazo fijaliana, maty ka nalevina, nidina tany amin'ny fiainan-tsy hita, nitsangana tamin'ny maty tamin'ny andro fahatelo, niakatra ho any an-danitra, mipetraka eo an-kavanan' Andriamanitra Ray Tsitoha, avy any no hiaviany hitsara ny velona sy ny maty.\n\nMino ny Fanahy Masina aho, ny Fiangonana Masina manerana izao tontolo izao, ny fiombonan'ny olona masina, ny famelan-keloka, ny fitsanganan'ny tena amin'ny maty ary ny fiainana mandrakizay.\n\nAmena.";

    private static final String LAHARANA_2_NIKEANA =
            "Isika mino an'Andriamanitra Iray, Ray Tsitoha, Mpanao ny lanitra sy ny tany ary ny zavatra rehetra na ny hita na ny tsy hita.\n\nAry mino an'i Jesoa Kristy Tompo iray, Zananilahy Tokan' Andriamanitra, nateraky ny Rainy talohan'izao rehetra izao, ny Mazava avy amin'ny Mazava, Andriamanitra tokoa avy amin'Andriamanitra, nateraka fa tsy natao, miray amin'ny Ray amin'ny zavatra rehetra; Izy no nahariana izao rehetra izao.\n\nNoho ny amintsika olombelona sady ho famonjena antsika dia nidina avy tany an-danitra Izy, ary nataon'ny Fanahy Masina nofo avy tamin'i Maria Virjiny, dia tonga olona Izy.\n\nNohomboana tao amin'ny hazo fijaliana ho fanavotana antsika, tamin'ny nanapahan'i Pontio Pilato Izy; nijaly Izy ka nalevina. Nitsangana tamin'ny maty tamin'ny andro fahatelo araka izay voasoratra Izy. Niakatra ho any an-danitra Izy, ary mipetraka ao an-tanana an-kavanan'ny Ray; avy any no hiaviany indray amin'ny voninahitra hitsara ny velona sy ny maty, ary mandrakizay ny Fanjakany.\n\nIsika mino ny Fanahy Masina, Tompo sady Mpanome aina, izay avy amin'ny Ray sy ny Zanaka ka itsaohana sy ankalazaina miaraka amin'ny Ray sy ny Zanaka; Izy dia niteny tamin'ny vavan'ny mpaminany.\n\nIsika mino ny Fiangonana Iray, Masina, miorina min'ny fanambaran'ny Apostoly ary manerana izao tontolo izao. Isika manaiky ny batisa iray ho famelan-keloka sady manantena ny fitsanganan'ny maty ary ny fiainana mandrakizay.\n\nAmena.";

    private static final String LAHARANA_2B_NISEANA =
            "Izaho mino an' Andriamanitra Tokana, Ray tsitoha, Mpanao ny lanitra sy ny tany ary ny zavatra rehetra, na ny hita na ny tsy hita.\n\nIzaho mino an' i Jesosy Kristy Tompo Tokana, Zanak' Andriamanitra Lahitokana; nateraky ny Ray talohan' ny fotoana rehetra; Andriamanitra avy amin' Andriamanitra; fahazavana avy amin' ny fahazavana, Andriamanitra marina avy amin' ny Andriamanitra marina; nateraka fa tsy noharina; miray Sobstansa (Izy maha-Izy Azy) amin'ny Ray; amin' ny alalany no nahariana ny zavatra rehetra.\n\nNoho isika olombelona sy ny famonjena antsika no nidinany avy any an-danitra, ary tonga nofo notorontoronin' ny Fanahy Masina tao an-kibon' i Maria virijiny ka natao olombelona; nohomboana tamin' ny hazo fijaliana koa hisolo antsika fony nanapaka Pontio Pilato; nijaly ary nalevina; ary nitsangana indray tamin' ny andro fahatelo araka ny Soratra Masina; niakatra ho any an-danitra; mipetraka eo ankavanan' ny Ray, ary ho avy indray amim-boninahitra hitsara ny velona sy ny maty, ary tsy hanam-pahataperana ny fanjakany.\n\nIzaho mino ny Fanahy Masina, Izay Tompo sady Mpamelona; Izay avy amin'ny Ray sy ny Zanaka; Izay itsaohana sy omem-boninahitra miaraka amin'ny Ray sy ny Zanaka; Izay niteny tamin' ny alàlan' ny mpaminany.\n\nIzaho mino ny Fiangonana tokana, masina, apostolika, manerana izao tontolo izao. Izaho manaiky ny batisa iray ho famelan-keloka, ary miandry ny fitsanganan'ny maty sy ny fiainana mandrakizay.\n\nAmena.";

    private static final String LAHARANA_3_SORATRA_MASINA =
            "Mino an’Andriamanitra Tsitoha aho, Izay Mpanao ny lanitra sy ny tany. Andriamanitra dia Fanahy. Andriamanitra dia fitiavana. Andriamanitra dia manjaka hatramin’ny taloha indrindra ka ho mandrakizay. Andriamanitra dia nampiseho ny fitiavany antsika, fa fony mbola mpanota isika, dia maty hamonjy antsika Kristy.\n\nMino an’i Jesoa Kristy, Zananilahy Tokana, Tompontsika aho. Tonga izy hitady sy hamonjy ny very. Izy no làlana sy fahamarinana ary fiainana. Izy dia tsy miova omaly sy anio ary mandrakizay.\n\nMino ny Fanahy Masina aho. Izy no manambara amin’ny fanahintsika fa zanak’ Andriamanitra isika. Fanahy iray ihany no nanaovam-batisa antsika rehetra ho tena iray. Ny fandresena izay enti-mandresy izao tontolo izao dia ny finoantsika. Tompo ô, ampitomboy ny finoanay. Amena";

    private static final String LAHARANA_4_VAVOLOMBELONA =
            "Manambara ny finoantsika an’i Jesoa Kristy isika, dia:\n- araka ny tenin’i Jaona Mpanao Batisa hoe: “Indro ny Zanak’ondrin’ Andriamanitra Izay manaisotra ny fahotan ‘izao tontolo izao” (Jao. 1: 29)\n- sy araka ny teny nataon’i Andrea hoe: “Efa nahita ny Mesia izahay” (Jao. 1: 41)\n- sy araka ny teny nataon’i Natanaela hoe: “Raby ô, Ianao no zanak’Andriamanitra, Ianao no Mpanjaka ny Israely” (Jao. 1: 49)\n- sy araka ny teny nataon’ny Samaritana hoe: “Ny tenanay no nandre, ka fantatray fa Izy tokoa no Mpamonjy izao tontolo izao” (Jao. 4: 42)\n- sy araka ny teny nataon’i Petera hoe: “Ianao no Kristy Zanak’Andriamanitra velona”, “Ianao no manana ny tenin’ny fiainana mandrakizay” (Mat. 16: 16; Jao. 6: 68)\n- ary araka ny teny nataon’i Tomasy hoe: “Tompoko sy Andriamanitro”. (Jao. 20: 28)\n\nAmen.";

    /** BASE_ITEMS: title, the card's title (split over lines), content. */
    private static final String[][] ITEMS = {
            {"Fanekem-pinoana Apostolika", null, LAHARANA_1_APOSTOLIKA},
            {"Fanekem-pinoana Nikeana", null, LAHARANA_2_NIKEANA},
            {"Fanekem-pinoana araka ny Soratra Masina", "Fanekem-pinoana\naraka ny Soratra Masina", LAHARANA_3_SORATRA_MASINA},
            {"Fanekem-pinoan'ireo vavolombelona niara-belona tamin'ny Tompo",
                    "Fanekem-pinoan'ireo\nvavolombelona niara-belona\ntamin'ny Tompo", LAHARANA_4_VAVOLOMBELONA},
            {"Fanekem-pinoana Niseana", null, LAHARANA_2B_NISEANA},
    };

    /** VavolombelonaContent STANZAS: the leader's cue, then the congregation's words and where they come from. */
    private static final String[][][] STANZAS = {
            {{"Manambara ny finoantsika an'i Jesoa Kristy isika, dia araka ny teny nataon'i Jaona mpanao Batisa hoe:"},
                    {"Indro ny Zanak'ondrin'Andriamanitra izay manaisotra ny fahotan'izao tontolo izao", "Jaona 1:29"}},
            {{"sy araka ny teny nataon'i Andrea hoe:"}, {"Efa nahita ny Mesia izahay", "Jaona 1:41"}},
            {{"sy araka ny teny nataon'i Natanaela hoe:"},
                    {"Raby ô, ianao no Kristy Zanak'Andriamanitra, Ianao no Mpanjakan'ny Israely", "Jaona 1:49"}},
            {{"sy araka ny teny nataon'ny samaritana hoe:"},
                    {"Ny tenanay no nandre, ka fantatray fa izy tokoa no Mpamonjy izao tontolo izao.", "Jaona 4:42"}},
            {{"sy araka ny teny nataon'i Petera hoe:"}, {"Ianao no Kristy Zanak'Andriamanitra velona.", "Matio 16:16"},
                    {"Ianao no manana ny tenin'ny fiainana mandrakizay.", "Jaona 6:68"}},
            {{"sy araka ny teny nataon'i Tomasy hoe:"}, {"Tompoko sy Andriamanitro", "Jaona 20:28"}},
    };

    private static final Pattern AMEN = Pattern.compile("^amen[a]?\\.?!?$", Pattern.CASE_INSENSITIVE);
    /** Body size drives the vertical rhythm. */
    private static final int BODY_SIZE = 18;

    private Palette p;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        p = Palette.of(this);
        int item = getIntent().getIntExtra("item", -1);
        String title = item >= 0 && item < ITEMS.length
                ? VerseText.normalizeTextPreservingMarkers(ITEMS[item][0]) : "Fanekem-pinoana";

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, title, null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalFadingEdgeEnabled(false);
        scroll.addView(item >= 0 && item < ITEMS.length ? details(item) : list());
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
    }

    private static void spaced(TextView t, float points, float size) {
        if (Build.VERSION.SDK_INT >= 21) t.setLetterSpacing(points / size);
    }

    /** The page title (28, regular) and the numbered cards. */
    private View list() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.text(this, "Fanekem-pinoana", 28, p.textPrimary, false);
        spaced(title, 0.5f, 28);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 12 + 16));
        box.addView(title);
        LinearLayout cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.VERTICAL);
        cards.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 24));
        for (int i = 0; i < ITEMS.length; i++) {
            final int index = i;
            LinearLayout card = new LinearLayout(this);
            card.setGravity(Gravity.CENTER_VERTICAL);
            int pad = Ui.dp(this, 16);
            card.setPadding(pad, pad, pad, pad);
            card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 16, 0));
            TextView badge = Ui.centered(this, String.valueOf(i + 1), 14, 0xFFFFFFFF, true);
            spaced(badge, 0.25f, 14);
            badge.setBackgroundDrawable(Ui.rounded(this, p.navBackground, 14, 0));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28));
            bl.rightMargin = Ui.dp(this, 12);
            card.addView(badge, bl);
            String shown = VerseText.normalizeTextPreservingMarkers(ITEMS[i][1] != null ? ITEMS[i][1] : ITEMS[i][0]);
            TextView text = Ui.text(this, shown, 16, p.textPrimary, false);
            spaced(text, 0.25f, 16);
            Ui.lineHeight(text, 24);
            card.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Ui.dimWhenPressed(card);
            card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    startActivity(new Intent(MiscActivity.this, MiscActivity.class).putExtra("item", index));
                }
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.bottomMargin = Ui.dp(this, 12);
            cards.addView(card, cl);
        }
        box.addView(cards);
        return box;
    }

    /** FanekemDetailsScreen: the title (24, heavy), then each line as a paragraph, "Amena" in accentBlue. */
    private View details(int item) {
        int textColor = p.dark ? p.readerText : p.textPrimary;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 32));
        TextView title = Ui.text(this, VerseText.normalizeTextPreservingMarkers(ITEMS[item][0]), 24, textColor, true);
        spaced(title, 0.2f, 24);
        title.setPadding(0, 0, 0, Ui.dp(this, 20));
        box.addView(title);
        String content = VerseText.normalizeTextPreservingMarkers(ITEMS[item][2]);
        if (content.contains("Manambara ny finoantsika") && content.contains("Jaona Mpanao Batisa")) {
            box.addView(witnesses(textColor));
            return box;
        }
        int gap = Math.round(BODY_SIZE * 0.7f);
        for (String para : content.split("\n", -1)) {
            if (para.trim().length() == 0) {
                box.addView(new View(this), new LinearLayout.LayoutParams(1, Ui.dp(this, 4)));
                continue;
            }
            boolean amen = AMEN.matcher(para.trim().toLowerCase(Locale.ROOT)).matches();
            TextView t = Ui.text(this, para, BODY_SIZE, amen ? p.accent : textColor, amen);
            Ui.lineHeight(t, 28);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (amen) tl.topMargin = Ui.dp(this, 4);
            tl.bottomMargin = Ui.dp(this, gap);
            box.addView(t, tl);
        }
        return box;
    }

    /** VavolombelonaContent: "Mpitarika" then the cue, "Fiangonana" then the indented words and their citation; "Amen!". */
    private View witnesses(int textColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        for (String[][] stanza : STANZAS) {
            LinearLayout s = new LinearLayout(this);
            s.setOrientation(LinearLayout.VERTICAL);
            s.addView(role("Mpitarika", p.accent));
            TextView leader = Ui.text(this, stanza[0][0], BODY_SIZE, textColor, false);
            Ui.lineHeight(leader, 26);
            leader.setPadding(0, 0, 0, Ui.dp(this, Math.round(BODY_SIZE * 0.5f)));
            s.addView(leader);
            s.addView(role("Fiangonana", textColor));
            for (int r = 1; r < stanza.length; r++) {
                LinearLayout block = new LinearLayout(this);
                block.setOrientation(LinearLayout.VERTICAL);
                block.setPadding(Ui.dp(this, 14), 0, 0, Ui.dp(this, Math.round(BODY_SIZE * 0.35f)));
                TextView words = Ui.text(this, stanza[r][0], BODY_SIZE, textColor, false);
                Ui.lineHeight(words, 26);
                if (Build.VERSION.SDK_INT >= 28) words.setTypeface(Typeface.create(Typeface.DEFAULT, 500, false));
                block.addView(words);
                TextView citation = Ui.text(this, stanza[r][1], 13, p.textSecondary, false);
                citation.setGravity(Gravity.RIGHT);
                citation.setPadding(0, Ui.dp(this, 2), 0, 0);
                block.addView(citation, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
                s.addView(block);
            }
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sl.bottomMargin = Ui.dp(this, Math.round(BODY_SIZE * 0.9f));
            box.addView(s, sl);
        }
        TextView amen = Ui.centered(this, "Amen!", 24, p.accent, true);
        amen.setPadding(0, Ui.dp(this, Math.round(BODY_SIZE * 0.5f)), 0, 0);
        box.addView(amen, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** roleLabel: 13, bold, spaced, in capitals. */
    private TextView role(String label, int color) {
        TextView t = Ui.text(this, label.toUpperCase(Locale.ROOT), 13, color, true);
        spaced(t, 0.4f, 13);
        t.setPadding(0, 0, 0, Ui.dp(this, Math.round(BODY_SIZE * 0.25f)));
        return t;
    }
}
