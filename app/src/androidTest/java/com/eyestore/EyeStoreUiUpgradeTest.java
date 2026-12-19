package com.eyestore;

import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.eyestore.ui.MainActivity;
import com.eyestore.ui.orders.OrderTrackingActivity;
import com.eyestore.ui.product.CompareActivity;
import com.eyestore.ui.profile.NotificationsActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class EyeStoreUiUpgradeTest {

    @Test
    public void customerTabsAndCatalogHaveNoHorizontalScrollMenus() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.bottom_navigation)).check(matches(isDisplayed()));
            onView(withId(R.id.productListFragment)).perform(click());

            scenario.onActivity(activity -> {
                View root = activity.findViewById(android.R.id.content);
                assertFalse("Catalog screen must not contain HorizontalScrollView menus",
                        containsHorizontalScrollView(root));
                assertNotNull(activity.findViewById(R.id.btn_open_categories));
                assertNotNull(activity.findViewById(R.id.btn_open_filters));
            });

            onView(withId(R.id.favoritesFragment)).perform(click());
            onView(withId(R.id.profileFragment)).perform(click());
        }
    }

    @Test
    public void compareAndNotificationsActivitiesLaunchCleanly() {
        try (ActivityScenario<CompareActivity> cmp = ActivityScenario.launch(CompareActivity.class)) {
            cmp.onActivity(a -> assertNotNull(a.findViewById(R.id.btn_compare_back)));
        }
        try (ActivityScenario<NotificationsActivity> noti = ActivityScenario.launch(NotificationsActivity.class)) {
            noti.onActivity(a -> assertNotNull(a.findViewById(R.id.recycler_notifications)));
        }
        try (ActivityScenario<OrderTrackingActivity> track = ActivityScenario.launch(OrderTrackingActivity.class)) {
            track.onActivity(a -> assertNotNull(a.getWindow()));
        }
    }

    private boolean containsHorizontalScrollView(View view) {
        if (view instanceof HorizontalScrollView && view.getVisibility() == View.VISIBLE) {
            return true;
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                if (containsHorizontalScrollView(group.getChildAt(i))) {
                    return true;
                }
            }
        }
        return false;
    }
}
