package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 2.20.2: every screen the app can open must be declared in AndroidManifest.xml.
 *
 * 2.20.1 shipped with FeedbackActivity and CoDevActivity missing from the manifest, so tapping
 * Co-developers on the phone closed the app with ActivityNotFoundException. The screen opened fine
 * in the tests because they build the activity directly, which never asks Android to find it.
 *
 * So this test asks the way the phone does: it reads the app's own classes, and for every screen
 * it asks the PackageManager whether the component exists, and then it opens both new screens the
 * way a person does - through the More options row - and resolves the intent that comes out.
 */
@RunWith(RobolectricTestRunner.class)
public class ManifestScreens20Test {

    static Context ctx() { return ApplicationProvider.getApplicationContext(); }

    /** Every class in the app package whose name ends in Activity, taken from the source. */
    static List<String> screenClasses() {
        List<String> out = new ArrayList<>();
        File dir = new File("src/main/java/com/parekoy/android");
        if (!dir.isDirectory()) dir = new File("app/src/main/java/com/parekoy/android");
        File[] files = dir.listFiles();
        assertNotNull("the app sources were not found from " + new File(".").getAbsolutePath(), files);
        for (File f : files) {
            String n = f.getName();
            if (!n.endsWith("Activity.java")) continue;
            out.add("com.parekoy.android." + n.substring(0, n.length() - 5));
        }
        return out;
    }

    @Test
    public void everyScreenInTheAppIsDeclaredInTheManifest() {
        List<String> screens = screenClasses();
        assertTrue("no screens found: the source scan is broken", screens.size() > 5);
        PackageManager pm = ctx().getPackageManager();
        List<String> missing = new ArrayList<>();
        for (String name : screens) {
            try {
                ActivityInfo info = pm.getActivityInfo(new ComponentName(ctx().getPackageName(), name), 0);
                assertNotNull(info);
            } catch (PackageManager.NameNotFoundException e) {
                missing.add(name);
            }
        }
        assertEquals("these screens are not in AndroidManifest.xml, so tapping them closes the app: "
                + missing, 0, missing.size());
    }

    @Test
    public void aSignedOutPhoneSeesOnlySendFeedback() {
        GoogleSignIn.signOut(ctx());
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        android.widget.ListView lv = a.moreDialog.getListView();
        int count = lv.getAdapter().getCount();
        assertEquals("Send feedback", lv.getAdapter().getItem(count - 1).toString());
        for (int i = 0; i < count; i++) {
            assertTrue("a signed-out phone must not be offered Co-developers: " + lv.getAdapter().getItem(i),
                    !"Co-developers".contentEquals(lv.getAdapter().getItem(i).toString()));
        }
    }

    @Test
    public void someoneElseSignedInSeesOnlySendFeedback() {
        GoogleSignIn.remember(ctx(), "maria@gmail.com", "Maria", "test-token",
                System.currentTimeMillis() + 3600_000L);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        android.widget.ListView lv = a.moreDialog.getListView();
        int count = lv.getAdapter().getCount();
        assertEquals("Send feedback", lv.getAdapter().getItem(count - 1).toString());
        for (int i = 0; i < count; i++) {
            assertTrue("only the owner sees Co-developers: " + lv.getAdapter().getItem(i),
                    !"Co-developers".contentEquals(lv.getAdapter().getItem(i).toString()));
        }
    }

    @Test
    public void theCoDeveloperScreenClosesItselfForAnyoneElse() {
        GoogleSignIn.remember(ctx(), "maria@gmail.com", "Maria", "test-token",
                System.currentTimeMillis() + 3600_000L);
        CoDevActivity a = Robolectric.buildActivity(CoDevActivity.class).setup().get();
        assertTrue("the screen must close for a non-owner", a.isFinishing());
    }

    @Test
    public void theTwoNewScreensAreNotExported() throws Exception {
        PackageManager pm = ctx().getPackageManager();
        for (String name : new String[]{"com.parekoy.android.FeedbackActivity", "com.parekoy.android.CoDevActivity"}) {
            ActivityInfo info = pm.getActivityInfo(new ComponentName(ctx().getPackageName(), name), 0);
            assertEquals(name + " must not be exported: nothing outside the app opens it",
                    false, info.exported);
        }
    }

    static void signInAsOwner() {
        GoogleSignIn.remember(ctx(), ctx().getString(R.string.owner_email), "Walter", "test-token",
                System.currentTimeMillis() + 3600_000L);
    }

    @Test
    public void moreOptionsOpensSendFeedbackAndCoDevelopers() {
        signInAsOwner();
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        while (Shadows.shadowOf(a).getNextStartedActivity() != null) { }

        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        android.widget.ListView lv = a.moreDialog.getListView();
        int count = lv.getAdapter().getCount();
        assertEquals("Send feedback", lv.getAdapter().getItem(count - 2).toString());
        assertEquals("Co-developers", lv.getAdapter().getItem(count - 1).toString());

        Shadows.shadowOf(a.moreDialog).clickOnItem(count - 2);
        ShadowLooper.idleMainLooper();
        Intent feedback = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("Send feedback started nothing", feedback);
        assertEquals(FeedbackActivity.class.getName(), feedback.getComponent().getClassName());
        assertNotNull("the phone could not find FeedbackActivity: " + feedback,
                a.getPackageManager().resolveActivity(feedback, 0));

        a.showMoreOptions();
        ShadowLooper.idleMainLooper();
        Shadows.shadowOf(a.moreDialog).clickOnItem(count - 1);
        ShadowLooper.idleMainLooper();
        Intent coders = Shadows.shadowOf(a).getNextStartedActivity();
        assertNotNull("Co-developers started nothing", coders);
        assertEquals(CoDevActivity.class.getName(), coders.getComponent().getClassName());
        assertNotNull("the phone could not find CoDevActivity: " + coders,
                a.getPackageManager().resolveActivity(coders, 0));
    }

    @Test
    public void theTwoNewScreensActuallyOpen() {
        for (Class<? extends Activity> c : new Class[]{FeedbackActivity.class, CoDevActivity.class}) {
            try {
                Activity a = Robolectric.buildActivity(c).setup().get();
                assertNotNull(a);
                assertNotNull("no title on " + c.getSimpleName(), a.getTitle());
            } catch (RuntimeException e) {
                fail(c.getSimpleName() + " did not open: " + e);
            }
        }
    }
}
