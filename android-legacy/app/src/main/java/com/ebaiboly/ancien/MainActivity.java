package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Home, as in MainScreen.tsx: the Bible or hymn reader under a top bar whose
 * title opens the selection, and the Baiboly / Fihirana pill floating at the
 * bottom. Sizes come from docs/legacy-ui-spec.md (sections 1 to 4).
 */
public class MainActivity extends Activity implements Menu.Host {
    static final int PICK_BIBLE = 1, PICK_HYMN = 2, SEARCH = 3, FAVORITES = 4, HISTORY = 5, NOTES = 6, CULT = 7,
            COLOR = 8, HELP = 9;
    private static final long DOUBLE_TAP_MS = 280;
    private Palette p;
    private float fontScale;
    /** Before anything was read: Marka 16, as MainScreen.tsx (defaultBook, currentChapter 16). */
    static final int FIRST_BOOK = 41, FIRST_CHAPTER = 16;
    private SharedPreferences prefs;
    private TextView title;
    private ListView list;
    private BottomNav nav;
    private boolean hymnMode;
    /** Verses chosen in the selection: from..to (to == 0: none); a range shows only those verses. */
    private int verseFrom, verseTo;
    /** from == to as a range of one verse (worship mode's selectedVerseRange), not one verse marked in the chapter. */
    private boolean oneVerseRange;
    /** Worship mode (CultModeContext) and its controls in the reader. */
    private CultMode cult;
    private CultPlayer.Progress cultProgress;
    private CultPlayer.Bar cultBar;
    private String hymnCategory = "ffpm";
    /** What is shown, for the action sheets and favorites. */
    private int book, chapter, hymnNumber;
    private String bookName, hymnId, hymnTitle, hymnNote;
    /** The history id of what was shown last: a chapter or hymn is logged when it changes, not at launch. */
    private String lastLogged;
    private long lastTap;
    private Object lastTapTarget;
    /** Notes of the chapter or hymn shown, the open bubble (or null) and its row. */
    private List<Notes.Note> notes = new ArrayList<Notes.Note>();
    private NoteBubble bubble;
    /** When the note the tutorial points at was written. */
    private String marked;
    private int bubbleRow, lastVerse;
    private boolean scrollToBubble;
    /** The action sheet is open; the room under the text it asked for (useSheetRoom). */
    private boolean sheetOpen;
    private int sheetRoom;
    private UndoBar undo;
    /** Highlights of the chapter or hymn shown (Marks), under marksKey; their offsets count in marksText. */
    private List<Marks.Mark> marks = new ArrayList<Marks.Mark>();
    private String marksKey, marksText = "";
    /** The same text verse by verse, for the marks to follow their words when it changes. */
    private List<Realign.Verse> marksVerses = new ArrayList<Realign.Verse>();
    private Highlighter highlighter;
    private int hymnGroups, chorusBase = -1;
    private final java.util.Map<Integer, Integer> stanzaBase = new java.util.HashMap<Integer, Integer>();
    // HymnNotes: the meaning notes of each stanza (and of the chorus), shown under its text.
    private final java.util.Map<Integer, List<String>> stanzaNotes = new java.util.HashMap<Integer, List<String>>();
    private List<String> chorusNotes = new ArrayList<String>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(Palette.PREFS, MODE_PRIVATE);
        hymnMode = prefs.getBoolean("hymnMode", false);
        final boolean fresh = state == null;
        if (Db.allReady(this)) {
            open(fresh);
            return;
        }
        // The first launch, or a new app: the texts are unpacked first, seconds on an old phone.
        setContentView(splash());
        new Thread("unpack") {
            @Override
            public void run() {
                try {
                    Db.bible(MainActivity.this);
                    Db.hymns(MainActivity.this);
                } catch (java.io.IOException e) {
                    // the reader says it (no room on the phone)
                }
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (isFinishing()) return;
                        open(fresh);
                        if (inFront) readerInFront();
                    }
                });
            }
        }.start();
    }

    /** SplashScreen in App.tsx: something turning, with the app's icon over it. */
    private View splash() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setBackgroundColor(Palette.of(this).backgroundPrimary);
        c.addView(new GuidePicture(this, R.drawable.ic_launcher, 1, 0), new LinearLayout.LayoutParams(Ui.dp(this, 96),
                Ui.dp(this, 96)));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36));
        pl.topMargin = Ui.dp(this, 24);
        c.addView(new android.widget.ProgressBar(this), pl);
        return c;
    }

    private void open(boolean fresh) {
        Tour.setReader(tourReader);
        if (Tour.active() == null) CultMode.endTutorial(this);
        // A session left running opens on its entry, as the RN propagator does once hydrated.
        cult = CultMode.load(this);
        applyCultEntry();
        rebuild();
        // A tapped verse notification, when the app was not running.
        if (fresh) readFrom(getIntent());
        Reminders.ensure(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstScreens()) return;
        inFront = true;
        if (list != null) readerInFront();
    }

    /** The reader is open and in front. */
    private void readerInFront() {
        // A colour chosen on the first screens.
        if (Palette.of(this).navBackground != p.navBackground) rebuild();
        if (!Tutorials.onboardingDone(this) && !toured) {
            toured = true;
            startTour(Tutorials.ONBOARDING);
        }
        if (invite) inviteToCult();
        Tour.enter(this, "screen");
        drillCult();
        Reports.flush(this);
        if (!siteAsked) {
            siteAsked = true;
            Patches.check(this);
            Updates.check(this, new Updates.Ready() {
                public boolean ready() {
                    return inFront && Tour.active() == null && Tutorials.onboardingDone(MainActivity.this);
                }
            });
        }
        // useKeepAwake: like a book left open, unless turned off in Mombamomba.
        if (AboutActivity.keepScreenOn(prefs)) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        inFront = false;
        Tour.leave(this);
        if (list == null) return;
        // The colour, the name of Jesus and the plans the widget shows may have just changed.
        Widget.refresh(this);
    }

    private void setVerses(int from, int to, boolean asRange) {
        verseFrom = from;
        verseTo = to;
        oneVerseRange = asRange && to > 0 && from == to;
    }

    // ---- Worship mode in the reader (MainScreen.tsx cult propagator, CultProgressBar, player bar) ----

    /**
     * The entry on screen drives the reader: the Bible at its chapter, a range
     * unless it is the whole chapter, or the hymn. False when no session runs.
     */
    private boolean applyCultEntry() {
        CultMode.Entry e = cult.current();
        if (e == null) return false;
        SharedPreferences.Editor ed = prefs.edit();
        if (e.bible()) {
            hymnMode = false;
            ed.putBoolean("hymnMode", false).putInt("book", e.bookId).putInt("chapter", e.chapter);
            if (e.isWholeChapter()) setVerses(0, 0, false);
            else setVerses(e.verseStart, e.verseEnd, true);
        } else {
            hymnMode = true;
            ed.putBoolean("hymnMode", true).putString("hymn", e.hymnId);
        }
        ed.commit();
        return true;
    }

    private void showCultEntry() {
        if (applyCultEntry()) show();
        refreshCult();
    }

    private void refreshCult() {
        if (cultBar == null) return;
        cultProgress.set(cult.index(), cult.active() ? cult.entries.size() : 0);
        cultBar.setVisibility(cult.active() ? View.VISIBLE : View.GONE);
        cultBar.set(cult.isFirst(), cult.isLast());
        drillCult();
    }

    /** The tutorial's "next and back" step: to the last entry, then back to the first (navDrill). */
    private boolean cultAtEnd;

    private void drillCult() {
        if (!Tour.step().equals("cultReaderNav") || !cult.active()) {
            cultAtEnd = false;
            return;
        }
        if (cult.isLast()) cultAtEnd = true;
        if (cultAtEnd && cult.isFirst()) {
            cultAtEnd = false;
            Tour.notify(this, "cultNavStepped");
        }
    }

    private final Tour.Reader tourReader = new Tour.Reader() {
        public void drive(String verb) {
            if (verb.equals("showBibleReader")) setMode(false);
        }

        public void tourStarted(String id) {
            if (!id.equals(Tutorials.CULT)) return;
            CultMode.beginTutorial(MainActivity.this);
            cult = CultMode.load(MainActivity.this);
            refreshCult();
        }

        public void tourEnded(String id) {
            if (id.equals(Tutorials.ONBOARDING)) {
                invite = true;
                if (inFront) inviteToCult();
            } else if (id.equals(Tutorials.CULT)) {
                CultMode.endTutorial(MainActivity.this);
                cult = CultMode.load(MainActivity.this);
                refreshCult();
                CultModeActivity.reload();
            }
        }
    };

    /** The worship tutorial is to be offered once the reader is in front (a selector may be, when the first is cut short). */
    private boolean invite, inFront;

    /** Offered, not forced: it stays in Toro-lalana. */
    private void inviteToCult() {
        invite = false;
        startActivityForResult(new Intent(this, OnboardingActivity.class).putExtra("cult", true), HELP);
    }

    /** Starts a tutorial once the reader has settled. */
    private void startTour(final String id) {
        list.postDelayed(new Runnable() {
            public void run() {
                if (!isFinishing()) Tour.start(MainActivity.this, id);
            }
        }, 400);
    }

    // ---- The first launch (App.tsx): the privacy text, the colours, the welcome, then the tutorial ----

    private static boolean welcomed, toured;
    private boolean siteAsked;
    private View menuButton;

    /** True while one of the first screens is to come; after an update, all but the privacy text come back once. */
    private boolean firstScreens() {
        if (!PrivacyPolicyActivity.accepted(prefs)) {
            // Refused: the app closes, and asks again next time.
            if (PrivacyPolicyActivity.refused) finish();
            else startActivity(new Intent(this, PrivacyPolicyActivity.class).putExtra("mandatory", true));
            PrivacyPolicyActivity.refused = false;
            welcomed = true; // it goes on to the colours by itself
            return true;
        }
        if (Tutorials.onboardingDone(this) || welcomed) return false;
        welcomed = true;
        startActivity(new Intent(this, PersonalizationActivity.class).putExtra("firstRun", true));
        return true;
    }

    private final CultPlayer.Listener cultControls = new CultPlayer.Listener() {
        public void prev() {
            cult.prev();
            showCultEntry();
        }

        /** ■ ends the session; the reader stays where it is. */
        public void stop() {
            cult.toggle(Boolean.FALSE);
            refreshCult();
            Tour.notify(MainActivity.this, "cultStopped");
        }

        public void next() {
            cult.next();
            showCultEntry();
        }
    };

    private void rebuild() {
        p = Palette.of(this);
        fontScale = Palette.fontScale(this);
        setContentView(buildLayout());
        Ui.statusBar(this, p.navBackground);
        show();
    }

    /** MainScreen.tsx: steps of 0.1 between 0.8 and 1.6; only the readers change. */
    public void changeFontScale(float delta) {
        float next = Math.round((fontScale + delta) * 10) / 10f;
        fontScale = Math.max(Palette.FONT_SCALE_MIN, Math.min(Palette.FONT_SCALE_MAX, next));
        prefs.edit().putFloat("font_scale", fontScale).commit();
        int top = list.getFirstVisiblePosition();
        show();
        list.setSelection(top);
    }

    public float fontScale() {
        return fontScale;
    }

    public boolean jesoa() {
        return "jesoa".equals(prefs.getString("jesus_name", "jesosy"));
    }

    public void toggleJesusName() {
        prefs.edit().putString("jesus_name", jesoa() ? "jesosy" : "jesoa").commit();
        if (!hymnMode) {
            int top = list.getFirstVisiblePosition();
            show();
            list.setSelection(top);
        }
    }

    public void openFavorites() {
        startActivityForResult(new Intent(this, FavoritesActivity.class).putExtra("hymnMode", hymnMode), FAVORITES);
    }

    public void openHistory() {
        startActivityForResult(new Intent(this, HistoryActivity.class).putExtra("hymnMode", hymnMode), HISTORY);
    }

    public void openNotes() {
        dropBubble();
        show();
        startActivityForResult(new Intent(this, NotesActivity.class), NOTES);
    }

    /** HamburgerMenuPopover 'misc': Fanekem-pinoana. */
    public void openMisc() {
        dropBubble();
        show();
        startActivity(new Intent(this, MiscActivity.class));
    }

    /** HamburgerMenuPopover 'personalization': Loko manokana. */
    public void openPersonalization() {
        dropBubble();
        show();
        startActivityForResult(new Intent(this, PersonalizationActivity.class), COLOR);
    }

    /** HamburgerMenuPopover 'help': Toro-lalana; a tutorial chosen there starts here. */
    public void openHelp() {
        dropBubble();
        show();
        startActivityForResult(new Intent(this, HelpActivity.class), HELP);
    }

    /** HamburgerMenuPopover 'about': Mombamomba. */
    public void openAbout() {
        dropBubble();
        show();
        startActivity(new Intent(this, AboutActivity.class));
    }

    /** HamburgerMenuPopover 'reminder': Ora famakiana tiana. */
    public void openReadingReminder() {
        dropBubble();
        show();
        startActivity(new Intent(this, ReadingReminderActivity.class));
    }

    /** HamburgerMenuPopover 'widget': Teny ho anao. */
    public void openTenyHoAnao() {
        dropBubble();
        show();
        startActivity(new Intent(this, TenyHoAnaoActivity.class));
    }

    /** HamburgerMenuPopover 'dictionary': Diksionera amin'ny Baiboly. */
    public void openDictionary() {
        dropBubble();
        show();
        startActivity(new Intent(this, DictionaryActivity.class));
    }

    /**
     * Back from a dictionary entry's "Vakio" (navigate('Home', {selectedVerse,
     * selectedVerseEnd})): the Bible at that range, even of one verse.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent); // for open(), if the texts are still being unpacked
        readFrom(intent);
    }

    /** readRange false: one verse, as a verse notification's navigate('Home', {selectedVerse}). */
    private void readFrom(Intent intent) {
        if (intent == null || !intent.hasExtra("readBook") || list == null) return;
        dropBubble();
        hymnMode = false;
        prefs.edit().putBoolean("hymnMode", false).putInt("book", intent.getIntExtra("readBook", 1))
                .putInt("chapter", intent.getIntExtra("readChapter", 1)).commit();
        setVerses(intent.getIntExtra("readFrom", 0), intent.getIntExtra("readTo", 0),
                intent.getBooleanExtra("readRange", true));
        show();
    }

    /** HamburgerMenuPopover 'cultMode': the Fotoam-pivavahana playlist (CultModeActivity). */
    public void openCultMode() {
        dropBubble();
        show();
        Tour.notify(this, "cultMenuSelected");
        startActivityForResult(new Intent(this, CultModeActivity.class), CULT);
    }

    /** Two taps on the same verse or stanza within 280 ms. */
    private boolean doubleTap(Object target) {
        long now = android.os.SystemClock.uptimeMillis();
        boolean twice = target.equals(lastTapTarget) && now - lastTap < DOUBLE_TAP_MS;
        lastTapTarget = twice ? null : target;
        lastTap = now;
        return twice;
    }

    private void logRead(String id, Runnable log) {
        if (lastLogged != null && !id.equals(lastLogged)) log.run();
        lastLogged = id;
    }

    public void toggleDark() {
        prefs.edit().putBoolean("dark", !p.dark).commit();
        int top = list.getFirstVisiblePosition();
        rebuild();
        list.setSelection(top);
        // The menu stays open over the repainted reader.
        menuButton.post(new Runnable() {
            public void run() {
                if (inFront) Menu.show(MainActivity.this, MainActivity.this, menuButton, false);
            }
        });
    }

    private boolean isSmall() {
        return Ui.screenDp(this, true) <= 360;
    }

    private boolean isXSmall() {
        return Ui.screenDp(this, true) <= 320;
    }

    private View buildLayout() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.readerBackground);
        // Android 15+ draws apps edge to edge; keep clear of the bars.
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int toolbar = Math.max(56, Ui.scale(this, 52, false));
        column.addView(buildTopBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, toolbar + 6)));

        list = new ListView(this);
        Tour.target("hlReaderArea", list);
        list.setDivider(null);
        list.setCacheColorHint(p.readerBackground);
        list.setBackgroundColor(p.readerBackground);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        // BibleReaderView / HymnReaderView: padding 16 / 14, and room under
        // the text for the floating pill: 28 + round(89 x 0.5) + 7.
        sheetRoom = 0;
        sheetOpen = false;
        list.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), baseBottom());
        list.setClipToPadding(false);
        list.setClipChildren(false); // favorite frames and note bars reach into the margins
        list.setItemsCanFocus(true); // the note bubble's text field
        // The reader, with worship mode's progress bar laid over its top edge.
        FrameLayout reader = new FrameLayout(this);
        reader.addView(list);
        cultProgress = new CultPlayer.Progress(this, p);
        reader.addView(cultProgress, CultPlayer.Progress.params(this));
        column.addView(reader, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);

        nav = new BottomNav(this, p, new BottomNav.Listener() {
            public void onMode(boolean hymns) {
                // The tutorial takes a tap on the side already open as the choice too.
                if (hymns == hymnMode) Tour.notify(MainActivity.this, hymns ? "choseHymnal" : "choseBible");
                setMode(hymns);
            }
        });
        root.addView(nav.view, nav.params());
        nav.lightForTour();
        cultBar = new CultPlayer.Bar(this, p, cultControls);
        root.addView(cultBar, CultPlayer.Bar.params(this));
        refreshCult();
        undo = new UndoBar(root);
        highlighter = new Highlighter(this, p, new Highlighter.Host() {
            public List<Marks.Mark> marks() {
                return marks;
            }

            public void marksChanged(List<Marks.Mark> next) {
                marks = next;
                Marks.save(MainActivity.this, marksKey, next, marksVerses);
                refreshKeepingPlace();
            }

            public String words(int start, int end) {
                return marksText.substring(Math.max(0, start), Math.min(marksText.length(), end));
            }

            public ViewGroup reader() {
                return list;
            }
        });
        // A scroll ends the selection, as the phone's own does.
        list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView v, int state) {
                if (state != SCROLL_STATE_IDLE && highlighter.active()) highlighter.clear();
                // useSheetRoom: each scroll end gives back the sheet's room that is out of view.
                if (state == SCROLL_STATE_IDLE && !sheetOpen && sheetRoom > 0) setRoom(roomInView());
            }

            public void onScroll(android.widget.AbsListView v, int first, int count, int total) {}
        });
        // BibleReaderView.tsx noteGutter: the 16 dp margin beside a note's bar opens the note.
        // The list keeps the touch, so a drag from the margin still scrolls.
        list.setOnTouchListener(new View.OnTouchListener() {
            private Notes.Note down;
            private float downX, downY;

            public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getAction()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        down = downX < list.getPaddingLeft() ? barNoteAt(downY) : null;
                        break;
                    case android.view.MotionEvent.ACTION_MOVE:
                        int slop = android.view.ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
                        if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) down = null;
                        break;
                    case android.view.MotionEvent.ACTION_UP:
                        if (down != null) {
                            final Notes.Note note = down;
                            list.post(new Runnable() {
                                public void run() {
                                    openStored(note);
                                }
                            });
                        }
                        down = null;
                        break;
                    case android.view.MotionEvent.ACTION_CANCEL:
                        down = null;
                        break;
                }
                return false;
            }
        });
        Ui.blueLightVeil(root, p);
        return root;
    }

    /** TopBar.tsx: ‹‹, the title (opens the selection), ››, search, menu. */
    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(p.navBackground);
        int pad = Ui.dp(this, 10);
        bar.setPadding(pad, Ui.dp(this, 6), pad, 0);

        View back = arrow("‹‹", -1);
        bar.addView(back, button());
        Tour.target("topbarPrev", back);
        title = Ui.centered(this, "", isSmall() ? 16 : 18, 0xFFFFFFFF, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Tour.notify(MainActivity.this, "open");
                Intent pick = new Intent(MainActivity.this,
                        hymnMode ? HymnSelectActivity.class : BibleSelectActivity.class);
                pick.putExtra("category", hymnCategory);
                pick.putExtra("book", prefs.getInt("book", FIRST_BOOK));
                pick.putExtra("chapter", prefs.getInt("chapter", FIRST_CHAPTER));
                startActivityForResult(pick, hymnMode ? PICK_HYMN : PICK_BIBLE);
            }
        });
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1));
        Tour.target("topbarTitle", title);
        View forward = arrow("››", 1);
        bar.addView(forward, button());
        Tour.target("topbarNext", forward);

        View search = new Icons.Search(this, 0xFFFFFFFF);
        search.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivityForResult(new Intent(MainActivity.this, GlobalSearchActivity.class), SEARCH);
            }
        });
        bar.addView(search, button());

        final View menu = new Icons.Hamburger(this, 0xFFFFFFFF);
        menuButton = menu;
        menu.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Menu.show(MainActivity.this, MainActivity.this, menu, true);
            }
        });
        bar.addView(menu, new LinearLayout.LayoutParams(Ui.dp(this, 55), ViewGroup.LayoutParams.FILL_PARENT));
        Tour.target("topbarMenu", menu);
        return bar;
    }

    /** iconButtonWidth: 40 on the smallest screens, otherwise max(40, scale(44)); full bar height. */
    private LinearLayout.LayoutParams button() {
        int w = isXSmall() ? 40 : Math.max(40, Ui.scale(this, 44, false));
        return new LinearLayout.LayoutParams(Ui.dp(this, w), ViewGroup.LayoutParams.FILL_PARENT);
    }

    private TextView arrow(String label, final int step) {
        TextView t = Ui.centered(this, label, isXSmall() ? 28 : 32, 0xFFFFFFFF, true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (hymnMode) stepHymn(step);
                else stepChapter(step);
            }
        });
        return t;
    }

    private void setMode(boolean hymns) {
        if (hymnMode == hymns) return;
        hymnMode = hymns;
        prefs.edit().putBoolean("hymnMode", hymns).commit();
        show();
        Tour.notify(this, hymns ? "choseHymnal" : "choseBible");
    }

    private void show() {
        nav.paint(hymnMode);
        // Leaving the chapter or hymn closes its note (MainScreen.tsx).
        if (bubble != null && !bubble.at(!hymnMode, prefs.getInt("book", FIRST_BOOK), prefs.getInt("chapter", FIRST_CHAPTER),
                prefs.getString("hymn", "ffpm_1"))) {
            dropBubble();
        }
        bubbleRow = -1;
        marked = null;
        if (highlighter != null) highlighter.clear();
        try {
            if (hymnMode) showHymn(prefs.getString("hymn", "ffpm_1"));
            else showChapter(prefs.getInt("book", FIRST_BOOK), prefs.getInt("chapter", FIRST_CHAPTER));
        } catch (Db.NoSpaceException e) {
            showMessage("Tsy ampy ny toerana ao amin'ny finday: mila "
                    + (e.neededBytes / (1024 * 1024) + 1) + " Mo malalaka ny e-Baiboly.");
        } catch (IOException e) {
            showMessage("Tsy nety nosokafana ny e-Baiboly: " + e.getMessage());
        }
        if (scrollToBubble && bubbleRow >= 0) list.setSelection(bubbleRow);
        scrollToBubble = false;
    }

    private void showMessage(String message) {
        title.setText("e-Baiboly");
        List<View> rows = new ArrayList<View>();
        rows.add(Ui.text(this, message, Palette.BODY, p.readerText, false));
        list.setAdapter(new Rows(rows));
    }

    private int sp(float sp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
    }

    // ---- Bible (spec section 3) ----

    private void showChapter(int book, int chapter) throws IOException {
        SQLiteDatabase db = Db.bible(this);
        String name = "";
        Cursor b = db.rawQuery("SELECT name FROM Books WHERE id = ?", new String[]{String.valueOf(book)});
        try {
            if (b.moveToFirst()) name = b.getString(0);
        } finally {
            b.close();
        }
        title.setText(BookNames.shortName(book, name) + " " + chapter);
        this.book = book;
        this.chapter = chapter;
        bookName = name;
        final String logName = name;
        final int logBook = book, logChapter = chapter;
        logRead("b:" + book + ":" + chapter, new Runnable() {
            public void run() {
                Store.logBible(MainActivity.this, logBook, logName, logChapter);
            }
        });

        List<View> rows = new ArrayList<View>();
        // Chapter heading: 18 bold centered, fixed size (does not follow A+/A-).
        SpannableStringBuilder head = new SpannableStringBuilder(BookNames.chapterHeading(book, name, chapter));
        boolean range = verseTo > 0 && (verseTo != verseFrom || oneVerseRange);
        if (verseTo > 0) {
            // rangeSuffix: ":16" for one verse, ":16\u201320" for several.
            append(head, verseTo != verseFrom ? " :" + verseFrom + "\u2013" + verseTo : " :" + verseFrom,
                    new ForegroundColorSpan(p.accent));
        }
        TextView heading = Ui.centered(this, head, 18, p.textPrimary, true);
        heading.setPadding(0, 0, 0, Ui.dp(this, 10));
        rows.add(heading);
        if (range) rows.add(rangeBanner());
        int target = 0;

        int size = Math.round(18 * fontScale);
        int numberSize = Math.round(14 * fontScale);
        int titleSize = Math.round(size * 1.03f);
        int lineHeight = Math.round(size * 1.3f) + 3;
        int raise = Ui.dp(this, 3 * fontScale);
        int sectionColor = Palette.alpha(p.textSecondary, 0.62f);

        boolean jesoa = jesoa();
        lastVerse = 0;
        Cursor last = db.rawQuery("SELECT MAX(verse_number) FROM Verses WHERE book_id = ? AND chapter = ?",
                new String[]{String.valueOf(book), String.valueOf(chapter)});
        try {
            if (last.moveToFirst()) lastVerse = last.getInt(0);
        } finally {
            last.close();
        }
        // noteMarksForVerses: the note over each verse (the latest-starting one wins), where notes start and end.
        notes = Notes.ofChapter(this, book, chapter);
        List<Notes.Note> byStart = new ArrayList<Notes.Note>(notes);
        Notes.sort(byStart);
        Notes.Note[] cover = new Notes.Note[lastVerse + 2];
        for (Notes.Note n : byStart) {
            for (int v = Math.max(1, n.verseStart); v <= Math.min(lastVerse, n.verseEnd); v++) cover[v] = n;
        }
        int[] budget = Notes.budget(Ui.screenDp(this, true));
        int previewSize = Math.round(18 * 0.88f * fontScale);
        int previewColor = Palette.alpha(p.accent, 0.7f);
        // buildChapterDisplay: each verse as the reader shows it, their words joined by "\n" for the marks.
        List<Object[]> verses = new ArrayList<Object[]>();
        Cursor c = db.rawQuery("SELECT verse_number, text, title, id FROM Verses"
                        + " WHERE book_id = ? AND chapter = ? ORDER BY verse_number",
                new String[]{String.valueOf(book), String.valueOf(chapter)});
        StringBuilder all = new StringBuilder();
        marksVerses = new ArrayList<Realign.Verse>();
        try {
            while (c.moveToNext()) {
                String rawTitle = c.isNull(2) ? null : c.getString(2);
                VerseText.Display d = VerseText.verse(book, Ui.jesusName(c.getString(1), jesoa),
                        rawTitle == null ? null : Ui.jesusName(rawTitle, jesoa));
                if (all.length() > 0) all.append('\n');
                verses.add(new Object[]{Integer.valueOf(c.getInt(0)), c.getString(1), rawTitle,
                        Integer.valueOf(c.getInt(3)), d, Integer.valueOf(all.length())});
                marksVerses.add(new Realign.Verse(c.getInt(0), all.length(), d.text));
                all.append(d.text);
            }
        } finally {
            c.close();
        }
        marksText = all.toString();
        marksKey = Marks.chapterKey(book, chapter);
        marks = Marks.load(this, marksKey, marksVerses);
        int watermark = p.dark ? 0xFF7A7A80 : 0xFF7C6B56;
        {
            for (Object[] row : verses) {
                int number = ((Integer) row[0]).intValue();
                VerseText.Display d = (VerseText.Display) row[4];
                int base = ((Integer) row[5]).intValue();
                if (range && (number < verseFrom || number > verseTo)) continue;
                if (verseTo > 0 && number == verseFrom) target = rows.size();
                if (bubble != null && bubble.draft.verseStart == number) {
                    bubbleRow = rows.size();
                    rows.add(holder(bubble.view));
                }
                SpannableStringBuilder s = new SpannableStringBuilder();
                String section = d.title;
                if (section != null && section.length() > 0) {
                    append(s, section + "\n", new StyleSpan(Typeface.ITALIC),
                            new ForegroundColorSpan(sectionColor), new AbsoluteSizeSpan(sp(titleSize)));
                }
                int frameFrom = s.length();
                Notes.Note starts = Notes.startingAt(notes, Notes.bible(book, chapter, number));
                if (starts != null) {
                    // A note starts here: the number in white on the accent, a tap opens the note.
                    append(s, " " + number + " ", new StyleSpan(Typeface.BOLD), new ForegroundColorSpan(0xFFFFFFFF),
                            new android.text.style.BackgroundColorSpan(p.accent),
                            new AbsoluteSizeSpan(sp(numberSize)), new Ui.Raise(raise));
                } else {
                    append(s, String.valueOf(number), new StyleSpan(Typeface.BOLD),
                            new ForegroundColorSpan(p.verseNumber), new AbsoluteSizeSpan(sp(numberSize)),
                            new Ui.Raise(raise));
                }
                int numberTo = s.length();
                s.append(' ');
                int textStart = s.length();
                words(s, d.lines, d.italicLines, watermark);
                int textEnd = s.length();
                // renderPlainWithRefs: "(Isaia 7:14)" in the verse's words, line by line, italic in accentBlue.
                List<BibleRefs.Segment> refs = new ArrayList<BibleRefs.Segment>();
                String shown = s.subSequence(textStart, textEnd).toString();
                int lineAt = 0;
                for (String line : shown.split("\n", -1)) {
                    if (line.indexOf('(') >= 0) {
                        for (BibleRefs.Segment r : BibleRefs.parseInline(line)) {
                            if (r.kind != 'r') continue;
                            BibleRefs.Segment at = new BibleRefs.Segment('r', textStart + lineAt + r.start, textStart + lineAt + r.end);
                            at.bookId = r.bookId;
                            at.chapter = r.chapter;
                            at.verseStart = r.verseStart;
                            at.verseEnd = r.verseEnd;
                            refs.add(at);
                            s.setSpan(new StyleSpan(Typeface.ITALIC), at.start, at.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            s.setSpan(new ForegroundColorSpan(p.accent), at.start, at.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        }
                    }
                    lineAt += line.length() + 1;
                }
                if (verseTo > 0 && !range && number == verseFrom) {
                    // 3.6: the chosen verse, selection blue behind its words.
                    s.setSpan(new android.text.style.BackgroundColorSpan(0x290A84FF), textStart, textEnd,
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
                applyMarks(s, textStart, base, d.text.length());
                // The footnotes [*...], each on its own line, italic in the watermark colour.
                for (String note : d.footnotes) {
                    append(s, "\n" + note, new StyleSpan(Typeface.ITALIC), new ForegroundColorSpan(watermark));
                }
                List<Object[]> previews = new ArrayList<Object[]>();
                for (Notes.Note n : byStart) {
                    if (Math.min(lastVerse, n.verseEnd) != number || n.text.trim().length() == 0) continue;
                    // "✎ the first words", italic, accent at 70 %, under the note's last verse.
                    int from = s.length() + 1;
                    append(s, "\n\u270E " + Notes.snippet(n.text, budget), new StyleSpan(Typeface.ITALIC),
                            new ForegroundColorSpan(previewColor), new AbsoluteSizeSpan(sp(previewSize)));
                    previews.add(new Object[]{Integer.valueOf(from), Integer.valueOf(s.length()), n});
                }

                VerseView t = new VerseView(number, ((Integer) row[3]).intValue(), (String) row[1], (String) row[2],
                        frameFrom, textStart);
                t.textEnd = textEnd;
                t.base = base;
                t.startNote = starts;
                // The tutorial shows the note written last.
                if (starts != null && (marked == null || starts.updatedAt.compareTo(marked) >= 0)) {
                    marked = starts.updatedAt;
                    Tour.target("noteMarker", t);
                }
                t.numberTo = numberTo;
                t.previews = previews;
                t.refs = refs;
                Notes.Note over = number <= lastVerse ? cover[number] : null;
                t.bar = over != null;
                t.barNote = over;
                t.barStart = over != null && (number <= 1 || cover[number - 1] != over);
                t.barEnd = over != null && cover[number + 1] != over;
                t.setText(s, TextView.BufferType.SPANNABLE);
                t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
                t.setTextColor(p.readerText);
                t.favorite = Store.isBibleFavorite(this, book, chapter, number);
                Ui.lineHeight(t, lineHeight);
                Ui.justify(t);
                t.setPadding(0, 0, 0, Ui.dp(this, 7));
                rows.add(t);
            }
        }
        list.setAdapter(new Rows(rows));
        // A new adapter starts at the top. setSelection(0) before the first measure
        // would put the heading against the bar, without the 14 dp padding.
        if (!range && target > 0) list.setSelection(target);
    }

    /** 3.7: shown over a verse range; its button brings back the whole chapter. */
    private View rangeBanner() {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundDrawable(Ui.rounded(this, 0x1A0A84FF, 12, 0));
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        TextView all = Ui.text(this, "Asehoy ny toko manontolo", 13, p.accent, true);
        all.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        all.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setVerses(0, 0, false);
                show();
            }
        });
        box.addView(all);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(0, 0, 0, Ui.dp(this, 10));
        wrap.addView(box);
        return wrap;
    }

    /** ‹‹ / ››: the chapter before or after, across books (Genesisy 1 .. Apokalypsy 22). */
    private void stepChapter(int step) {
        int book = prefs.getInt("book", FIRST_BOOK), chapter = prefs.getInt("chapter", FIRST_CHAPTER) + step;
        try {
            SQLiteDatabase db = Db.bible(this);
            if (chapter < 1) {
                if (book <= 1) return;
                book--;
                chapter = chaptersOf(db, book);
            } else if (chapter > chaptersOf(db, book)) {
                if (book >= 66) return;
                book++;
                chapter = 1;
            }
        } catch (IOException e) {
            return;
        }
        openChapter(book, chapter);
    }

    private static int chaptersOf(SQLiteDatabase db, int book) {
        Cursor c = db.rawQuery("SELECT chapters FROM Books WHERE id = ?", new String[]{String.valueOf(book)});
        try {
            return c.moveToFirst() ? c.getInt(0) : 1;
        } finally {
            c.close();
        }
    }

    /** ‹‹ / ››: the nearest hymn number below or above, in the same hymn book. */
    private void stepHymn(int step) {
        String id = prefs.getString("hymn", "ffpm_1");
        try {
            Cursor c = Db.hymns(this).rawQuery("SELECT n.id FROM Hymns h JOIN Hymns n ON n.category = h.category"
                    + " WHERE h.id = ? AND " + (step > 0 ? "n.number > h.number ORDER BY n.number"
                    : "n.number < h.number ORDER BY n.number DESC") + " LIMIT 1", new String[]{id});
            try {
                if (!c.moveToFirst()) return;
                prefs.edit().putString("hymn", c.getString(0)).commit();
            } finally {
                c.close();
            }
        } catch (IOException e) {
            return;
        }
        show();
    }

    private void openChapter(int book, int chapter) {
        setVerses(0, 0, false);
        prefs.edit().putInt("book", book).putInt("chapter", chapter).commit();
        show();
    }

    // ---- Hymns (spec section 4) ----

    private void showHymn(String hymnId) throws IOException {
        SQLiteDatabase db = Db.hymns(this);
        List<View> rows = new ArrayList<View>();
        notes = Notes.ofHymn(this, hymnId);
        Cursor h = db.rawQuery("SELECT number, category, title, note, authors FROM Hymns WHERE id = ?",
                new String[]{hymnId});
        try {
            if (h.moveToFirst()) {
                hymnCategory = h.isNull(1) ? "ffpm" : h.getString(1);
                this.hymnId = hymnId;
                hymnNumber = h.getInt(0);
                hymnTitle = h.isNull(2) ? "" : h.getString(2);
                hymnNote = h.isNull(3) ? null : h.getString(3);
                final String logId = hymnId, logCategory = h.isNull(1) ? null : h.getString(1);
                final int logNumber = hymnNumber;
                logRead("h:" + hymnId, new Runnable() {
                    public void run() {
                        Store.logHymn(MainActivity.this, logId, logCategory, logNumber);
                    }
                });
                title.setText(Hymnals.topTitle(h.getString(1), h.getInt(0)));
                View header = hymnHeader(h.isNull(2) ? null : h.getString(2),
                        h.isNull(3) ? null : h.getString(3), h.isNull(4) ? null : h.getString(4));
                if (header != null) rows.add(header);
            }
        } finally {
            h.close();
        }
        // The whole hymn's note: its bubble, then its preview, under the header.
        if (bubble != null && bubble.draft.stanza == null) {
            bubbleRow = rows.size();
            rows.add(holder(bubble.view));
        }
        Notes.Note wholeNote = Notes.startingAt(notes, Notes.hymn(hymnId, null));
        if (wholeNote != null) {
            View pv = notePreview(wholeNote);
            pv.setPadding(Ui.dp(this, 2), 0, 0, Ui.dp(this, 14));
            rows.add(pv);
        }

        // HymnReaderView.tsx: stanzas in order, the chorus after each one.
        String chorus = null;
        List<Integer> numbers = new ArrayList<Integer>();
        List<String[]> stanzas = new ArrayList<String[]>();
        // buildHymnDisplay: every row's trimmed text, joined by "\n", for the marks' offsets.
        StringBuilder all = new StringBuilder();
        marksVerses = new ArrayList<Realign.Verse>();
        stanzaBase.clear();
        stanzaNotes.clear();
        chorusNotes = new ArrayList<String>();
        chorusBase = -1;
        hymnGroups = 0;
        Cursor c = db.rawQuery("SELECT verse_number, heading, text, is_chorus FROM HymnVerses"
                + " WHERE hymn_id = ? ORDER BY verse_number", new String[]{hymnId});
        try {
            while (c.moveToNext()) {
                if (c.getPosition() > 0) all.append('\n');
                int base = all.length();
                HymnNotes hn = HymnNotes.split(c.getString(2));
                String stanza = VerseText.trim(hn.text);
                marksVerses.add(new Realign.Verse(c.getInt(0), base, stanza));
                all.append(stanza);
                if (c.getInt(3) != 0) {
                    if (chorus == null) {
                        chorus = hn.text;
                        chorusNotes = hn.notes;
                        chorusBase = base;
                    }
                } else {
                    if (!stanzaBase.containsKey(Integer.valueOf(c.getInt(0)))) {
                        stanzaBase.put(Integer.valueOf(c.getInt(0)), Integer.valueOf(base));
                    }
                    if (!hn.notes.isEmpty()) stanzaNotes.put(Integer.valueOf(c.getInt(0)), hn.notes);
                    numbers.add(Integer.valueOf(c.getInt(0)));
                    stanzas.add(new String[]{c.isNull(1) ? null : c.getString(1), hn.text});
                }
            }
        } finally {
            c.close();
        }
        marksText = all.toString();
        marksKey = Marks.hymnKey(hymnId);
        marks = Marks.load(this, marksKey, marksVerses);
        for (int i = 0; i < stanzas.size(); i++) {
            int number = numbers.get(i).intValue();
            if (bubble != null && bubble.draft.stanza != null && bubble.draft.stanza.intValue() == number) {
                bubbleRow = rows.size();
                rows.add(holder(bubble.view));
            }
            if (i == 0 && bubble != null && bubble.draft.stanza != null && bubble.draft.stanza.intValue() == 0) {
                bubbleRow = rows.size(); // the chorus bubble goes inside this block, above the chorus
            }
            rows.add(stanzaBlock(number, stanzas.get(i)[0], stanzas.get(i)[1], chorus, i == 0));
        }
        if (stanzas.isEmpty() && chorus != null) {
            if (bubble != null && bubble.draft.stanza != null) bubbleRow = rows.size();
            rows.add(stanzaBlock(0, null, null, chorus, true));
        }
        list.setAdapter(new Rows(rows));
    }

    /** Title 24 x s weight 800 (fixed line height 24), then note and authors 13 x s italic. */
    private View hymnHeader(String hymnTitle, String note, String authorsJson) {
        String authors = Hymnals.authors(authorsJson);
        if (empty(hymnTitle) && empty(note) && empty(authors)) return null;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 14));
        if (!empty(hymnTitle)) {
            TextView t = Ui.text(this, hymnTitle, 24 * fontScale, p.readerText, true);
            Ui.lineHeight(t, 24); // HymnReaderView headerTitle: lineHeight 24, not scaled
            box.addView(t);
        }
        String[] small = {note, authors};
        for (int i = 0; i < small.length; i++) {
            if (empty(small[i])) continue;
            TextView t = Ui.text(this, small[i], 13 * fontScale, p.textSecondary, false);
            t.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            LinearLayout.LayoutParams lp = wrap();
            lp.topMargin = Ui.dp(this, 6);
            box.addView(t, lp);
        }
        return box;
    }

    /**
     * A stanza card (number column 24, text column padded 8, radius 12,
     * padding 10) and, under it, the chorus card when the hymn has one.
     * number 0 = a hymn that is only a chorus.
     */
    /** HymnReaderView meaningNotes: each note under the text, as the Bible reader writes its footnotes. */
    private void addMeaningNotes(LinearLayout parent, List<String> list) {
        if (list == null) return;
        for (String note : list) {
            TextView tv = Ui.text(this, "[*" + note + "]", 18 * 0.88f * fontScale, p.textSecondary, false);
            tv.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            tv.setPadding(0, Ui.dp(this, 6), 0, 0);
            parent.addView(tv, wrap());
        }
    }

    private View stanzaBlock(int number, String heading, String text, String chorus, boolean first) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(0, 0, 0, Ui.dp(this, 20));
        int pad = Ui.dp(this, 10);

        if (text != null) {
            final Notes.Note note = Notes.startingAt(notes, Notes.hymn(hymnId, Integer.valueOf(number)));
            NoteCard card = new NoteCard(note);
            card.setBackgroundDrawable(Ui.rounded(this, p.dark ? 0x04FFFFFF : 0x03000000, 12, 0));
            card.setPadding(pad, pad, pad, pad);
            TextView n = Ui.text(this, String.valueOf(number), 18 * fontScale, p.verseNumber, true);
            if (note != null) {
                // A note on this stanza: the number in a pill (min width 26, radius 13); a tap opens the note.
                n = Ui.centered(this, String.valueOf(number), 18 * fontScale, 0xFFFFFFFF, true);
                n.setBackgroundDrawable(Ui.rounded(this, p.accent, 13, 0));
                n.setMinWidth(Ui.dp(this, 26));
                n.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
                n.setOnClickListener(opener(note));
                LinearLayout numberColumn = new LinearLayout(this);
                numberColumn.addView(n, wrap());
                card.addView(numberColumn, wrap());
            } else {
                card.addView(n, new LinearLayout.LayoutParams(Ui.dp(this, 24), ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(Ui.dp(this, 8), 0, 0, 0);
            if (!empty(heading)) {
                TextView hd = Ui.text(this, heading, 13 * fontScale, p.textSecondary, false);
                hd.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
                LinearLayout.LayoutParams lp = wrap();
                lp.bottomMargin = Ui.dp(this, 4);
                col.addView(hd, lp);
            }
            Integer base = stanzaBase.get(Integer.valueOf(number));
            col.addView(lines(text, false, base == null ? -1 : base.intValue()));
            addMeaningNotes(col, stanzaNotes.get(Integer.valueOf(number)));
            if (note != null) col.addView(notePreview(note));
            card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            stanzaTaps(card, number, text);
            block.addView(card);
        }

        if (chorus != null) {
            if (first && bubble != null && bubble.draft.stanza != null && bubble.draft.stanza.intValue() == 0) {
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (text != null) bp.topMargin = Ui.dp(this, 10);
                block.addView(holder(bubble.view), bp);
            }
            final Notes.Note note = Notes.startingAt(notes, Notes.hymn(hymnId, Integer.valueOf(0)));
            NoteCard card = new NoteCard(note);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundDrawable(Ui.rounded(this, p.dark ? 0x05FFFFFF : 0x04000000, 12, 0));
            card.setPadding(pad, pad, pad, pad);
            TextView label = Ui.text(this, Hymnals.CHORUS, 13 * fontScale, p.verseNumber, true);
            if (note != null) {
                // The chorus pill: radius 10, padding 8 / 1.
                label.setTextColor(0xFFFFFFFF);
                label.setBackgroundDrawable(Ui.rounded(this, p.accent, 10, 0));
                label.setPadding(Ui.dp(this, 8), Ui.dp(this, 1), Ui.dp(this, 8), Ui.dp(this, 1));
                label.setOnClickListener(opener(note));
            }
            LinearLayout.LayoutParams lp = wrap();
            lp.bottomMargin = Ui.dp(this, 6);
            card.addView(label, lp);
            View body = lines(chorus, true, chorusBase);
            body.setPadding(Ui.dp(this, 8), 0, 0, 0);
            card.addView(body);
            if (first) addMeaningNotes(card, chorusNotes); // the chorus repeats; its notes show once
            if (note != null && first) {
                View pv = notePreview(note);
                pv.setPadding(Ui.dp(this, 8), pv.getPaddingTop(), 0, pv.getPaddingBottom());
                card.addView(pv);
            }
            stanzaTaps(card, 0, chorus);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (text != null) cp.topMargin = Ui.dp(this, 10);
            block.addView(card, cp);
        }
        return block;
    }

    private View.OnClickListener opener(final Notes.Note note) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                openStored(note);
            }
        };
    }

    /** HymnReaderView: the note glyph (14) and the first words, 15 x s italic accent at 70 %; a tap opens it. */
    private View notePreview(Notes.Note note) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 4 + 6), 0, Ui.dp(this, 4));
        row.addView(new NoteGlyph(), new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        TextView t = Ui.text(this, Notes.snippet(note.text, Notes.budget(Ui.screenDp(this, true))), 15 * fontScale,
                Palette.alpha(p.accent, 0.7f), false);
        t.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        t.setPadding(Ui.dp(this, 6), 0, 0, 0);
        row.addView(t, wrap());
        row.setOnClickListener(opener(note));
        return row;
    }

    /** NoteGlyph: a rounded accent square with two white lines. */
    private final class NoteGlyph extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        NoteGlyph() {
            super(MainActivity.this);
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float u = getWidth() / 14f;
            paint.setColor(Palette.alpha(p.accent, 0.7f));
            c.drawRoundRect(new android.graphics.RectF(0, 0, 14 * u, 14 * u), 3 * u, 3 * u, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawRect(3 * u, 4.5f * u, 11 * u, 5.8f * u, paint);
            c.drawRect(3 * u, 8.2f * u, 9 * u, 9.5f * u, paint);
        }
    }

    /**
     * A stanza or chorus card with the note bar at left 3, top and bottom 10, 3 wide.
     * HymnReaderView.tsx noteGutter: a tap on the card's left 10 dp opens the note.
     */
    private final class NoteCard extends LinearLayout {
        private final Notes.Note note;
        private final boolean bar;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private boolean gutter;
        private float downX, downY;

        NoteCard(Notes.Note note) {
            super(MainActivity.this);
            this.note = note;
            this.bar = note != null;
            paint.setColor(Palette.alpha(p.accent, 0.55f));
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            switch (e.getAction()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    gutter = bar && downX < Ui.dp(MainActivity.this, 10);
                    if (gutter) return true;
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (gutter) {
                        int slop = android.view.ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
                        if (Math.abs(e.getX() - downX) > slop || Math.abs(e.getY() - downY) > slop) gutter = false;
                        return true;
                    }
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    if (gutter) {
                        gutter = false;
                        post(new Runnable() {
                            public void run() {
                                openStored(note);
                            }
                        });
                        return true;
                    }
                    break;
                case android.view.MotionEvent.ACTION_CANCEL:
                    if (gutter) {
                        gutter = false;
                        return true;
                    }
                    break;
            }
            return super.onTouchEvent(e);
        }

        @Override
        protected void dispatchDraw(android.graphics.Canvas c) {
            super.dispatchDraw(c);
            if (!bar) return;
            float u = getResources().getDisplayMetrics().density;
            c.drawRoundRect(new android.graphics.RectF(3 * u, 10 * u, 6 * u, getHeight() - 10 * u), 1.5f * u, 1.5f * u, paint);
        }
    }

    /** Hymn lines: 18 x s, line height round(18 x s x 1.7), left aligned. */
    private TextView lines(String text, boolean italic, int base) {
        final ReaderText t = new ReaderText(this);
        String words = VerseText.trim(text);
        SpannableStringBuilder s = new SpannableStringBuilder(words);
        if (base >= 0) applyMarks(s, 0, base, words.length());
        t.setText(s, TextView.BufferType.SPANNABLE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18 * fontScale);
        t.setTextColor(p.readerText);
        if (italic) t.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        Ui.lineHeight(t, Math.round(18 * fontScale * 1.7f));
        // Each stanza and each copy of the chorus is selected on its own.
        t.base = base;
        t.textStart = 0;
        t.textEnd = words.length();
        t.group = ++hymnGroups;
        final float[] touch = new float[2];
        t.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    touch[0] = e.getX();
                    touch[1] = e.getY();
                }
                return false;
            }
        });
        t.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                return highlighter.begin(t, touch[0], touch[1]);
            }
        });
        return t;
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static boolean empty(String s) {
        return s == null || s.trim().length() == 0;
    }

    private static void append(SpannableStringBuilder s, String text, Object... spans) {
        int start = s.length();
        s.append(text);
        for (int i = 0; i < spans.length; i++) {
            s.setSpan(spans[i], start, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    /** A verse's lines: block italics in the watermark colour, inline italics between their markers. */
    private static void words(SpannableStringBuilder s, List<String> lines, List<Integer> italicLines, int watermark) {
        for (int li = 0; li < lines.size(); li++) {
            if (li > 0) s.append('\n');
            int lineStart = s.length(), italicFrom = -1;
            String raw = lines.get(li);
            for (int i = 0; i < raw.length(); i++) {
                char ch = raw.charAt(i);
                if (ch == VerseText.ITALIC_START) {
                    italicFrom = s.length();
                } else if (ch == VerseText.ITALIC_END) {
                    if (italicFrom >= 0 && s.length() > italicFrom) {
                        s.setSpan(new StyleSpan(Typeface.ITALIC), italicFrom, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    italicFrom = -1;
                } else {
                    s.append(ch);
                }
            }
            if (italicFrom >= 0 && s.length() > italicFrom) {
                s.setSpan(new StyleSpan(Typeface.ITALIC), italicFrom, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if (italicLines.contains(Integer.valueOf(li)) && s.length() > lineStart) {
                s.setSpan(new StyleSpan(Typeface.ITALIC), lineStart, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                s.setSpan(new ForegroundColorSpan(watermark), lineStart, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    /** The marks over a text whose words start at textStart in s and at base in the marks offsets. */
    private void applyMarks(SpannableStringBuilder s, int textStart, int base, int length) {
        for (Marks.Mark m : marks) {
            int a = Math.max(m.start, base), b = Math.min(m.end, base + length);
            if (b <= a) continue;
            Object span;
            if (Marks.HIGHLIGHT.equals(m.style)) {
                if (m.color == null) continue;
                span = new android.text.style.BackgroundColorSpan(Marks.dim(m.color, p.dark));
            } else if (Marks.BOLD.equals(m.style)) {
                span = new StyleSpan(Typeface.BOLD);
            } else if (Marks.ITALIC.equals(m.style)) {
                span = new StyleSpan(Typeface.ITALIC);
            } else if (Marks.UNDERLINE.equals(m.style)) {
                span = new android.text.style.UnderlineSpan();
            } else {
                continue;
            }
            s.setSpan(span, textStart + a - base, textStart + b - base, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    // 2.3: a horizontal swipe on the reader changes mode: right = Fihirana, left = Baiboly.
    private float downX, downY;
    private long downAt;
    private boolean swiping, swipeOff;

    /** Back ends a selection first, as the phone's own does. */
    @Override
    public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK && highlighter != null && highlighter.active()) {
            highlighter.clear();
            return true;
        }
        // Back closes the open note, saving it, before it leaves the app.
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK && bubble != null) {
            bubbleHost.closeBubble(true);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (list == null) return super.dispatchTouchEvent(e);
        // While words are being selected, the finger stretches the selection.
        if (highlighter != null && highlighter.onTouch(e)) return super.dispatchTouchEvent(e);
        float dpx = getResources().getDisplayMetrics().density;
        switch (e.getAction()) {
            case android.view.MotionEvent.ACTION_DOWN:
                downX = e.getRawX();
                downY = e.getRawY();
                downAt = e.getEventTime();
                swiping = false;
                // Only on the reader, not on the bars.
                int[] at = new int[2];
                list.getLocationOnScreen(at);
                int[] navAt = new int[2];
                nav.view.getLocationOnScreen(navAt);
                swipeOff = downY < at[1] || downY > navAt[1];
                break;
            case android.view.MotionEvent.ACTION_MOVE:
                if (swipeOff || swiping) break;
                float dx = (e.getRawX() - downX) / dpx, dy = (e.getRawY() - downY) / dpx;
                if (Math.abs(dx) > 18) {
                    // Captured only if it starts as a quick horizontal move, else it's a long press.
                    if (Math.abs(dx) > 1.35f * Math.abs(dy) && Math.abs(dy) <= 80 && e.getEventTime() - downAt < 300) {
                        swiping = true;
                    } else {
                        swipeOff = true;
                    }
                }
                break;
            case android.view.MotionEvent.ACTION_UP:
                if (swiping) {
                    float total = (e.getRawX() - downX) / dpx, vertical = Math.abs(e.getRawY() - downY) / dpx;
                    swiping = false;
                    if (vertical <= 80) {
                        if (total >= 60) setMode(true);
                        else if (total <= -60) setMode(false);
                    }
                    e.setAction(android.view.MotionEvent.ACTION_CANCEL);
                }
                break;
            default:
                break;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (list == null) return; // still unpacking
        if (request == COLOR) {
            int top = list.getFirstVisiblePosition();
            rebuild();
            list.setSelection(top);
            return;
        }
        if (request == CULT) {
            // Back from the playlist: its edits may have moved the session (the propagator
            // follows currentEntry), and ▶ or a row tap asks to show the entry (cultShow).
            CultMode.Entry before = cult.current();
            cult = CultMode.load(this);
            CultMode.Entry after = cult.current();
            boolean moved = after != null && (before == null || !after.id.equals(before.id));
            if (moved || (data != null && data.getBooleanExtra("cultShow", false))) showCultEntry();
            else refreshCult();
            return;
        }
        if (request == PICK_BIBLE && cult.active()) {
            // The selector has worship's controls too: ■ may have ended the session,
            // ‹ or › asks to show the entry they moved to.
            cult = CultMode.load(this);
            if (data != null && data.getBooleanExtra("cultShow", false)) {
                showCultEntry();
                return;
            }
            refreshCult();
        }
        if (result != RESULT_OK || data == null) return;
        if (request == HELP) {
            startTour(data.getStringExtra("tour"));
            return;
        }
        if (request == PICK_BIBLE || request == PICK_HYMN) Tour.notify(this, "selected");
        if (request == NOTES) {
            // NotesScreen: navigate('Home', {openNoteId}) and the reader opens the note.
            Notes.Note n = Notes.byId(this, data.getStringExtra("note"));
            if (n == null) return;
            if (n.bible) {
                prefs.edit().putInt("book", n.bookId).putInt("chapter", n.chapter).putBoolean("hymnMode", false).commit();
                setVerses(0, 0, false);
            } else {
                prefs.edit().putString("hymn", n.hymnId).putBoolean("hymnMode", true).commit();
            }
            hymnMode = !n.bible;
            show();
            openStored(n);
            return;
        }
        if (request == PICK_BIBLE) {
            if (data.getBooleanExtra("hymnMode", false)) {
                setMode(true);
                return;
            }
            prefs.edit().putInt("book", data.getIntExtra("book", 1))
                    .putInt("chapter", data.getIntExtra("chapter", 1)).commit();
            setVerses(data.getIntExtra("verseFrom", 0), data.getIntExtra("verseTo", 0), false);
            show();
        } else if (request == PICK_HYMN) {
            prefs.edit().putString("hymn", data.getStringExtra("hymn")).commit();
            show();
        } else if (request == SEARCH || request == FAVORITES || request == HISTORY) {
            // A hymn, or a verse from the verse list (navigate('Home', ...) in the RN app).
            String hymn = data.getStringExtra("hymn");
            if (hymn != null) {
                prefs.edit().putString("hymn", hymn).putBoolean("hymnMode", true).commit();
                hymnMode = true;
            } else {
                prefs.edit().putInt("book", data.getIntExtra("book", 1))
                        .putInt("chapter", data.getIntExtra("chapter", 1)).putBoolean("hymnMode", false).commit();
                hymnMode = false;
                setVerses(data.getIntExtra("verseFrom", 0), data.getIntExtra("verseTo", 0), false);
            }
            show();
        }
    }

    // ---- Verse and stanza actions (spec 3.8.1, VerseActionPopover / HymnActionPopover) ----

    private static final int SELECTED = 0x290A84FF; // rgba(10,132,255,0.16)

    /**
     * A verse of the Bible reader: double tap opens its action sheet; a
     * favorite is framed from its number to its last word, a heart on the
     * frame's bottom-right corner (3.6).
     */
    private final class VerseView extends ReaderText {
        final int number, id, frameFrom;
        final String text, section;
        boolean favorite;
        /** Notes: one starting here (its number ends at numberTo), the margin bar, the previews {from, to, note}. */
        Notes.Note startNote, barNote;
        int numberTo;
        boolean bar, barStart, barEnd;
        List<Object[]> previews = new ArrayList<Object[]>();
        /** The parenthesized refs in the words (bibleRefs), as offsets in the text. */
        List<BibleRefs.Segment> refs = new ArrayList<BibleRefs.Segment>();
        private float touchX, touchY;
        private final android.graphics.Paint frame = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG),
                badge = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private android.text.style.BackgroundColorSpan selection;

        VerseView(int number, int id, String text, String section, int frameFrom, int textStart) {
            super(MainActivity.this);
            this.number = number;
            this.id = id;
            this.text = text;
            this.section = section;
            this.frameFrom = frameFrom;
            this.textStart = textStart;
            setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    // A long press selects the word under the finger (the highlight bubble follows).
                    return highlighter.begin(VerseView.this, touchX, touchY);
                }
            });
            frame.setStyle(android.graphics.Paint.Style.STROKE);
            frame.setStrokeWidth(Ui.dp(MainActivity.this, 1.5f));
            frame.setColor(Palette.alpha(p.accent, 0.55f));
            badge.setColor(p.readerBackground);
            setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    BibleRefs.Segment ref = refAt(touchX, touchY);
                    if (ref != null) {
                        // A reference tap is never the first half of a double-tap.
                        lastTapTarget = null;
                        openInlineRef(ref);
                        return;
                    }
                    Notes.Note tapped = noteAt(touchX, touchY);
                    if (tapped != null) openStored(tapped);
                    else if (doubleTap(VerseView.this)) openVerseSheet(VerseView.this);
                }
            });
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                touchX = e.getX();
                touchY = e.getY();
            }
            return super.onTouchEvent(e);
        }

        /** The ref under (x, y), if any. */
        private BibleRefs.Segment refAt(float x, float y) {
            android.text.Layout l = getLayout();
            if (l == null || refs.isEmpty()) return null;
            int line = l.getLineForVertical(Math.round(y) - getTotalPaddingTop());
            int at = l.getOffsetForHorizontal(line, x - getTotalPaddingLeft());
            for (BibleRefs.Segment r : refs) if (at >= r.start && at < r.end) return r;
            return null;
        }

        /** The note whose highlighted number or preview is under (x, y), if any. */
        private Notes.Note noteAt(float x, float y) {
            android.text.Layout l = getLayout();
            if (l == null || (startNote == null && previews.isEmpty())) return null;
            int line = l.getLineForVertical(Math.round(y) - getTotalPaddingTop());
            int at = l.getOffsetForHorizontal(line, x - getTotalPaddingLeft());
            if (startNote != null && at >= frameFrom && at <= numberTo) return startNote;
            for (Object[] pv : previews) {
                if (at >= ((Integer) pv[0]).intValue() - 1 && at <= ((Integer) pv[1]).intValue()) return (Notes.Note) pv[2];
            }
            return null;
        }

        void select(boolean on) {
            android.text.Spannable sp = (android.text.Spannable) getText();
            if (on && selection == null) {
                selection = new android.text.style.BackgroundColorSpan(SELECTED);
                sp.setSpan(selection, textStart, textEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (!on && selection != null) {
                sp.removeSpan(selection);
                selection = null;
            }
        }

        /** The note's margin bar in this verse: {top, bottom}, or null. Inset 4 where the note starts and ends. */
        float[] barSpan() {
            android.text.Layout l = getLayout();
            if (!bar || l == null) return null;
            float u = getResources().getDisplayMetrics().density;
            float top = barStart ? getPaddingTop() + l.getLineTop(l.getLineForOffset(frameFrom)) + 4 * u : 0;
            float bottom = barEnd ? getPaddingTop() + l.getLineBottom(l.getLineCount() - 1) - 4 * u : getHeight();
            return new float[]{top, bottom};
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            android.text.Layout l = getLayout();
            if (l == null) return;
            float u = getResources().getDisplayMetrics().density, half = frame.getStrokeWidth() / 2;
            float[] span = barSpan();
            if (span != null) {
                // The note's margin bar: x 6 in the reader's 16 dp margin, 3 wide.
                badge.setColor(Palette.alpha(p.accent, 0.55f));
                c.drawRoundRect(new android.graphics.RectF(-10 * u, span[0], -7 * u, span[1]), 1.5f * u, 1.5f * u, badge);
                badge.setColor(p.readerBackground);
            }
            if (!favorite) return;
            float top = getPaddingTop() + l.getLineTop(l.getLineForOffset(frameFrom)) - 2 * u;
            float bottom = getPaddingTop() + l.getLineBottom(l.getLineForOffset(Math.max(0, textEnd - 1))) + 2 * u;
            float left = -6 * u, right = getWidth() + 4 * u;
            c.drawRoundRect(new android.graphics.RectF(left + half, top + half, right - half, bottom - half),
                    10 * u, 10 * u, frame);
            c.drawCircle(right, bottom, 9 * u, badge);
            android.graphics.drawable.Drawable heart = getResources().getDrawable(R.drawable.menu_heart).mutate();
            heart.setColorFilter(p.accent, android.graphics.PorterDuff.Mode.SRC_IN);
            int r = Math.round(5.5f * u);
            heart.setBounds(Math.round(right) - r, Math.round(bottom) - r, Math.round(right) + r, Math.round(bottom) + r);
            heart.draw(c);
        }
    }

    // ---- Cross references (MainScreen.tsx openCrossReferences, its SheetModal) ----

    /** useBibleData getCrossReferences: OpenBible.info's, most voted first, at most 200. */
    private void openCrossReferences(int verse) {
        final int b = book, ch = chapter, vn = verse;
        final SheetDialog sheet = SheetDialog.show(this, bookName + " " + ch + ":" + vn,
                modalState(true, "Mitady..."), "Hidio", null);
        new Background().later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                List<Object[]> refs = new ArrayList<Object[]>();
                android.database.Cursor c = Db.bible(MainActivity.this).rawQuery(
                        "SELECT cr.to_chapter, cr.to_verse_start, cr.to_verse_end, b_to.id, b_to.name"
                                + " FROM CrossReferences cr JOIN Books b_to ON b_to.id = cr.to_book"
                                + " WHERE cr.from_book = ? AND cr.from_chapter = ? AND cr.from_verse = ?"
                                + " ORDER BY cr.votes DESC LIMIT 200",
                        new String[]{String.valueOf(b), String.valueOf(ch), String.valueOf(vn)});
                try {
                    while (c.moveToNext()) {
                        refs.add(new Object[]{Integer.valueOf(c.getInt(3)), c.getString(4),
                                Integer.valueOf(c.getInt(0)), Integer.valueOf(c.getInt(1)), Integer.valueOf(c.getInt(2))});
                    }
                } finally {
                    c.close();
                }
                return refs;
            }

            @SuppressWarnings("unchecked")
            public void show(Object result) {
                if (!sheet.showing()) return;
                List<Object[]> refs = result == null ? new ArrayList<Object[]>() : (List<Object[]>) result;
                sheet.setContent(refs.isEmpty() ? modalState(false, "Tsy misy cross-reference.")
                        : crossRefList(sheet, refs));
            }
        }, 0);
    }

    /** modalState: a spinner (while loading) and a 15 pt hint, centered, padding 28 / 20, 10 apart. */
    private View modalState(boolean loading, String hint) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 28), Ui.dp(this, 20), Ui.dp(this, 28));
        if (loading) {
            android.widget.ProgressBar spin = new android.widget.ProgressBar(this);
            if (Build.VERSION.SDK_INT >= 21) {
                spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(p.navBackground));
            }
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            sl.bottomMargin = Ui.dp(this, 10);
            box.addView(spin, sl);
        }
        box.addView(Ui.centered(this, hint, 15, p.textSecondary, false));
        return box;
    }

    /** Rows of 52 min, padding 20, "Book ch:range" in the reader's colour and a ›; a tap opens that chapter. */
    private View crossRefList(final SheetDialog sheet, List<Object[]> refs) {
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setVerticalFadingEdgeEnabled(false);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        for (int i = 0; i < refs.size(); i++) {
            Object[] r = refs.get(i);
            final int toBook = ((Integer) r[0]).intValue(), toChapter = ((Integer) r[2]).intValue();
            int start = ((Integer) r[3]).intValue(), end = ((Integer) r[4]).intValue();
            String range = start == end ? String.valueOf(start) : start + "-" + end;
            if (i > 0) {
                View rule = new View(this);
                rule.setBackgroundColor(p.divider);
                rows.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1));
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Ui.dp(this, 52));
            row.setPadding(Ui.dp(this, 20), 0, Ui.dp(this, 20), 0);
            row.setBackgroundDrawable(Ui.pressable(this, 0, Palette.alpha(p.navBackground, 0.08f), 0));
            TextView text = Ui.text(this, r[1] + " " + toChapter + ":" + range, 16, p.readerText, false);
            text.setPadding(0, 0, Ui.dp(this, 12), 0);
            row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView chevron = Ui.text(this, "›", 24, p.textSecondary, false);
            Ui.lineHeight(chevron, 26);
            row.addView(chevron);
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    // handleCrossRefPress: the Bible at that book and chapter.
                    sheet.dismiss();
                    hymnMode = false;
                    prefs.edit().putBoolean("hymnMode", false).putInt("book", toBook).putInt("chapter", toChapter).commit();
                    setVerses(0, 0, false);
                    show();
                }
            });
            rows.addView(row);
        }
        scroll.addView(rows);
        return scroll;
    }

    private void openVerseSheet(final VerseView v) {
        v.select(true);
        Tour.notify(this, "verseActionOpened");
        List<ActionSheet.Item> items = new ArrayList<ActionSheet.Item>();
        final Notes.Note here = Notes.bible(book, chapter, v.number), existing = Notes.startingAt(notes, here);
        items.add(new ActionSheet.Item(MenuIcons.NOTES, existing != null ? "Jereo ny naoty" : "Hanoratra naoty",
                new Runnable() {
                    public void run() {
                        openNote(existing, here);
                    }
                }));
        items.add(new ActionSheet.Item(MenuIcons.ARROWS, "Jereo ny concordance", new Runnable() {
            public void run() {
                openCrossReferences(v.number);
            }
        }));
        items.add(new ActionSheet.Item(MenuIcons.HEART, "Ampidiro ao amin'ny ankafizina", new Runnable() {
            public void run() {
                Store.addBibleFavorite(MainActivity.this, v.id, book, chapter, v.number, v.text, v.section, bookName);
                v.favorite = true;
                v.invalidate();
            }
        }));
        items.add(new ActionSheet.Item(MenuIcons.SHARE, "Zarao", new Runnable() {
            public void run() {
                startActivity(new Intent(MainActivity.this, ShareActivity.class).putExtra("book", book)
                        .putExtra("bookName", bookName).putExtra("chapter", chapter).putExtra("verse", v.number));
            }
        }));
        ActionSheet.show(this, bookName + " " + chapter + ":" + v.number, items, "Misy diso?", new Runnable() {
            public void run() {
                report("bible", bookName + " " + chapter + ":" + v.number, v.text);
            }
        }, new Runnable() {
            public void run() {
                v.select(false);
                sheetClosed();
            }
        }, new ActionSheet.Covered() {
            public void covered(int height, final int top) {
                sheetOpened(height, new Runnable() {
                    public void run() {
                        revealVerse(v, top);
                    }
                });
            }
        });
    }

    /** A stanza card (number) or the chorus card (0): double tap opens the hymn's action sheet. */
    private void stanzaTaps(final View card, final int stanza, final String text) {
        View.OnClickListener tap = new View.OnClickListener() {
            public void onClick(View v) {
                if (doubleTap(card)) openHymnSheet(card, stanza, text);
            }
        };
        card.setOnClickListener(tap);
        forwardTaps((ViewGroup) card, tap);
    }

    /** The card's texts take long presses (selection); their taps still count as the card's. */
    private static void forwardTaps(ViewGroup g, View.OnClickListener tap) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ReaderText) v.setOnClickListener(tap);
            else if (v instanceof ViewGroup) forwardTaps((ViewGroup) v, tap);
        }
    }

    /** "Misy diso?": the report sheet over the reader. */
    private void report(String type, String reference, String text) {
        startActivity(new Intent(this, ReportActivity.class).putExtra("type", type).putExtra("reference", reference)
                .putExtra("text", text));
    }

    private void openHymnSheet(final View card, final int stanza, final String text) {
        final android.graphics.drawable.Drawable normal = card.getBackground();
        card.setBackgroundDrawable(Ui.rounded(this, SELECTED, 12, 0));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        final String cat = hymnCategory == null || hymnCategory.length() == 0 ? ""
                : hymnCategory.toUpperCase(java.util.Locale.ENGLISH) + " ";
        String reference = cat + "Fihirana " + hymnNumber + " \u00B7 " + (stanza == 0 ? Hymnals.CHORUS : String.valueOf(stanza));
        List<ActionSheet.Item> items = new ArrayList<ActionSheet.Item>();
        final Notes.Note part = Notes.hymn(hymnId, Integer.valueOf(stanza)), whole = Notes.hymn(hymnId, null);
        final Notes.Note partNote = Notes.startingAt(notes, part), wholeNote = Notes.startingAt(notes, whole);
        items.add(new ActionSheet.Item(MenuIcons.NOTES, partNote != null ? "Jereo ny naoty" : "Hanoratra naoty",
                new Runnable() {
                    public void run() {
                        openNote(partNote, part);
                    }
                }));
        items.add(new ActionSheet.Item(MenuIcons.NOTE, wholeNote != null ? "Jereo ny naoty momba ny hira"
                : "Naoty momba ny hira", new Runnable() {
            public void run() {
                openNote(wholeNote, whole);
            }
        }));
        items.add(new ActionSheet.Item(MenuIcons.HEART, "Ampidiro ao amin'ny ankafizina", new Runnable() {
            public void run() {
                Store.addHymnFavorite(MainActivity.this, hymnId, hymnNumber, hymnCategory, hymnTitle, hymnNote);
            }
        }));
        items.add(new ActionSheet.Item(MenuIcons.SHARE, "Zarao", new Runnable() {
            public void run() {
                startActivity(new Intent(MainActivity.this, ShareActivity.class).putExtra("hymn", hymnId)
                        .putExtra("stanza", stanza));
            }
        }));
        ActionSheet.show(this, reference, items, "Misy diso?", new Runnable() {
            public void run() {
                // openHymnReportModal's reference.
                report("hymn", "Fihirana " + hymnNumber + (cat.length() == 0 ? "" : " (" + cat.trim() + ")") + " - "
                        + (stanza == 0 ? Hymnals.CHORUS : "Couplet " + stanza), text);
            }
        }, new Runnable() {
            public void run() {
                card.setBackgroundDrawable(normal);
                card.setPadding(Ui.dp(MainActivity.this, 10), Ui.dp(MainActivity.this, 10),
                        Ui.dp(MainActivity.this, 10), Ui.dp(MainActivity.this, 10));
                sheetClosed();
            }
        }, new ActionSheet.Covered() {
            public void covered(int height, final int top) {
                sheetOpened(height, new Runnable() {
                    public void run() {
                        revealStanza(card, top);
                    }
                });
            }
        });
    }

    // ---- Room under the text for the action sheet (useSheetRoom.ts) and the reveal (BibleReaderView, HymnReaderView) ----

    /** BibleReaderView / HymnReaderView REVEAL_MARGIN. */
    private static final int REVEAL_MARGIN = 12;

    /** The list's own room under the text, for the floating pill: 28 + round(89 x 0.5) + 7. */
    private int baseBottom() {
        return Ui.dp(this, 28 + 45 + 7);
    }

    private void setRoom(int room) {
        if (room == sheetRoom) return;
        sheetRoom = room;
        list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(), baseBottom() + room);
    }

    /** How much of the room shows: none unless the last row is in view. */
    private int roomInView() {
        if (sheetRoom == 0 || list.getCount() == 0 || list.getLastVisiblePosition() < list.getCount() - 1) return 0;
        View last = list.getChildAt(list.getChildCount() - 1);
        if (last == null) return 0;
        return Math.min(sheetRoom, Math.max(0, list.getHeight() - (last.getBottom() + baseBottom())));
    }

    /** The sheet is open: room as high as it, then, once laid out, the reveal. */
    private void sheetOpened(int height, final Runnable reveal) {
        sheetOpen = true;
        final ViewTreeObserver.OnGlobalLayoutListener[] once = new ViewTreeObserver.OnGlobalLayoutListener[1];
        once[0] = new ViewTreeObserver.OnGlobalLayoutListener() {
            private boolean done;

            public void onGlobalLayout() {
                if (done) return;
                done = true;
                list.post(new Runnable() {
                    public void run() {
                        ViewTreeObserver o = list.getViewTreeObserver();
                        if (o.isAlive()) o.removeGlobalOnLayoutListener(once[0]);
                        if (sheetOpen) reveal.run();
                    }
                });
            }
        };
        list.getViewTreeObserver().addOnGlobalLayoutListener(once[0]);
        setRoom(height);
        list.requestLayout();
    }

    /** Closing keeps the part of the room in view, so the text doesn't jump. */
    private void sheetClosed() {
        sheetOpen = false;
        setRoom(roomInView());
    }

    /** BibleReaderView: just far enough, the verse right above the sheet, or at the top when it was above the view or is too long. */
    private void revealVerse(VerseView v, int sheetTop) {
        android.text.Layout l = v.getLayout();
        if (v.getParent() != list || l == null) return;
        int[] at = new int[2], in = new int[2];
        list.getLocationOnScreen(in);
        v.getLocationOnScreen(at);
        float y = at[1] - in[1] + v.getPaddingTop();
        float top = y + l.getLineTop(l.getLineForOffset(v.frameFrom)), bottom = y + l.getLineBottom(l.getLineCount() - 1);
        float visible = sheetTop - in[1], m = Ui.dp(this, REVEAL_MARGIN);
        if (top >= 0 && bottom <= visible) return;
        scrollListBy(Math.round(top < 0 ? top - m : Math.min(top - m, bottom + m - visible)));
    }

    /** HymnReaderView: the stanza right above the sheet, or at the top when it was above the view or is too long. */
    private void revealStanza(View card, int sheetTop) {
        if (card.getWindowToken() == null) return;
        int[] at = new int[2], in = new int[2];
        list.getLocationOnScreen(in);
        card.getLocationOnScreen(at);
        int top = at[1] - in[1], bottom = top + card.getHeight(), m = Ui.dp(this, REVEAL_MARGIN);
        int visibleBottom = Math.min(list.getHeight(), sheetTop - in[1]);
        int delta = 0;
        if (top < m) delta = top - m;
        else if (bottom > visibleBottom - m) delta = Math.min(bottom + m - visibleBottom, top - m);
        if (Math.abs(delta) >= 1) scrollListBy(delta);
    }

    /**
     * A 250 ms scroll that slows at the end (ScrollView.scrollTo animated), in steps of our own on every
     * Android: the list's smoothScrollBy stops when the window loses focus, which the sheet opening does.
     */
    private void scrollListBy(final int delta) {
        if (delta == 0) return;
        final long start = android.os.SystemClock.uptimeMillis();
        list.post(new Runnable() {
            private int done;

            public void run() {
                float t = Math.min(1f, (android.os.SystemClock.uptimeMillis() - start) / 250f);
                int target = Math.round(delta * (1 - (1 - t) * (1 - t)));
                View first = list.getChildAt(0);
                if (first == null) return;
                list.setSelectionFromTop(list.getFirstVisiblePosition(),
                        first.getTop() - list.getPaddingTop() - (target - done));
                done = target;
                if (t < 1f) list.postDelayed(this, 16);
            }
        });
    }

    // ---- Notes (NoteBubble.tsx, UndoBar.tsx) ----

    private final NoteBubble.Host bubbleHost = new NoteBubble.Host() {
        public void closeBubble(boolean save) {
            if (bubble == null) return;
            NoteBubble b = bubble;
            bubble = null;
            b.hideKeyboard();
            if (save) {
                Notes.Note gone = b.commit();
                if (gone != null) deleted(gone);
            }
            refreshKeepingPlace();
            Tour.notify(MainActivity.this, "noteClosed");
        }

        public void deleted(final Notes.Note note) {
            undo.show("Voafafa ny naoty", 16 + 72, new Runnable() {
                public void run() {
                    Notes.save(MainActivity.this, note);
                    refreshKeepingPlace();
                }
            });
        }
    };

    /** Closes the bubble, saving it, without redrawing (the caller redraws). */
    private void dropBubble() {
        if (bubble == null) return;
        NoteBubble b = bubble;
        bubble = null;
        b.hideKeyboard();
        Tour.notify(this, "noteClosed");
        Notes.Note gone = b.commit();
        if (gone != null) bubbleHost.deleted(gone);
    }

    private void refreshKeepingPlace() {
        int top = list.getFirstVisiblePosition();
        View first = list.getChildAt(0);
        int offset = first == null ? 0 : first.getTop() - list.getPaddingTop();
        show();
        list.setSelectionFromTop(top, offset);
    }

    private void openStored(Notes.Note note) {
        openNote(note, note);
    }

    /** handleInlineBibleRefPress: the Bible at the cited verses, as a range even of one verse. */
    private void openInlineRef(BibleRefs.Segment r) {
        dropBubble();
        hymnMode = false;
        prefs.edit().putBoolean("hymnMode", false).putInt("book", r.bookId).putInt("chapter", r.chapter).commit();
        setVerses(r.verseStart, r.verseEnd, true);
        show();
    }

    /** The note whose margin bar runs at height y of the list (at least 8 dp high, as in RN), if any. */
    private Notes.Note barNoteAt(float y) {
        float min = Ui.dp(this, 8);
        for (int i = 0; i < list.getChildCount(); i++) {
            View c = list.getChildAt(i);
            if (!(c instanceof VerseView)) continue;
            VerseView v = (VerseView) c;
            float[] span = v.barSpan();
            if (v.barNote == null || span == null) continue;
            float top = c.getTop() + span[0], bottom = Math.max(c.getTop() + span[1], top + min);
            if (y >= top && y <= bottom) return v.barNote;
        }
        return null;
    }

    /** Opens the bubble on a saved note, or on a new one anchored as `at`, and scrolls it to the top. */
    private void openNote(Notes.Note stored, Notes.Note at) {
        dropBubble();
        String label = null, part = null;
        if (!at.bible) {
            String cat = hymnCategory == null || hymnCategory.length() == 0 ? ""
                    : hymnCategory.toUpperCase(java.util.Locale.ENGLISH) + " ";
            label = cat + hymnNumber + " \u00B7 ";
            part = at.stanza == null ? (hymnTitle == null ? "" : hymnTitle.trim())
                    : at.stanza.intValue() == 0 ? Hymnals.CHORUS : String.valueOf(at.stanza);
        }
        bubble = new NoteBubble(this, p, bubbleHost, stored, stored != null ? null : at.copy(), bookName,
                label, part, Math.max(at.verseEnd, lastVerse), jesoa());
        scrollToBubble = true;
        Tour.target("noteBubble", bubble.view);
        show();
        Tour.notify(this, "noteOpened");
    }

    /** A row for the bubble: a new frame each time, the bubble moving out of the last one. */
    private static View holder(View bubble) {
        if (bubble.getParent() != null) ((ViewGroup) bubble.getParent()).removeView(bubble);
        FrameLayout f = new FrameLayout(bubble.getContext());
        f.addView(bubble);
        return f;
    }

    /** The reader's rows: the heading, then verses or stanza blocks, built once per chapter. */
    private static final class Rows extends BaseAdapter {
        private final List<View> rows;

        Rows(List<View> rows) {
            this.rows = rows;
        }

        public int getCount() {
            return rows.size();
        }

        public Object getItem(int i) {
            return rows.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        @Override
        public int getItemViewType(int i) {
            return IGNORE_ITEM_VIEW_TYPE;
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
            return rows.get(i);
        }
    }
}
