package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

/** Which tutorials are done (TutorialContext.tsx), under the RN keys. */
final class Tutorials {
    static final String ONBOARDING = "onboarding", CULT = "cultMode";
    private static final String ONBOARDING_DONE = "@onboarding_done";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    static boolean done(Context c, String id) {
        return "done".equals(prefs(c).getString("@tutorial_status:" + id, null));
    }

    /** The first one is stamped with the version: the welcome comes back once after an update. */
    static void markDone(Context c, String id) {
        SharedPreferences.Editor e = prefs(c).edit().putString("@tutorial_status:" + id, "done");
        if (id.equals(ONBOARDING)) e.putString(ONBOARDING_DONE, version(c));
        e.commit();
    }

    static boolean onboardingDone(Context c) {
        String v = prefs(c).getString(ONBOARDING_DONE, null);
        return "true".equals(v) || version(c).equals(v);
    }

    private Tutorials() {}
}
